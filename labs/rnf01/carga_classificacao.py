"""RNF01: usuarios simultaneos classificando avaliacoes de competencia; mede a latencia no cliente.

Meta: 95% das classificacoes em ate 2 s com 300 usuarios simultaneos, sem erros.

Uso: python carga_classificacao.py [segundos] [usuarios] [pensar] [base]
  segundos  duracao da medicao, depois da rampa (padrao 60)
  usuarios  usuarios simultaneos (padrao 300)
  pensar    pausa de cada usuario entre uma classificacao e outra, em segundos (padrao 1; 0 = saturacao)
  base      http://localhost:8081/api (gateway, padrao) ou http://localhost:8080 (Core direto)

Cada usuario envia POST /colaboradores/{id}/avaliacoes com notas aleatorias. Os colaboradores de teste sao
criados no inicio, com e-mails unicos por execucao. So entram nas estatisticas as requisicoes iniciadas
depois da rampa, quando todos os usuarios ja estao ativos. Sai com codigo 1 se a meta nao for atingida.
"""
import concurrent.futures as cf
import json
import random
import statistics
import sys
import threading
import time
import urllib.error
import urllib.request
import uuid

SEGUNDOS = int(sys.argv[1]) if len(sys.argv) > 1 else 60
USUARIOS = int(sys.argv[2]) if len(sys.argv) > 2 else 300
PENSAR = float(sys.argv[3]) if len(sys.argv) > 3 else 1.0
BASE = sys.argv[4] if len(sys.argv) > 4 else "http://localhost:8081/api"
COLABORADORES = 50
RAMPA = 10
META_MS = 2000


def chamar(metodo, caminho, corpo=None):
    dados = json.dumps(corpo).encode() if corpo is not None else None
    requisicao = urllib.request.Request(BASE + caminho, data=dados, method=metodo,
                                        headers={"Content-Type": "application/json"})
    inicio = time.perf_counter()
    try:
        with urllib.request.urlopen(requisicao, timeout=30) as resposta:
            return resposta.status, (time.perf_counter() - inicio) * 1000, resposta.read()
    except urllib.error.HTTPError as erro:
        return erro.code, (time.perf_counter() - inicio) * 1000, b""
    except OSError:
        # Conexao recusada ou timeout: conta como erro, com o tempo ate a falha.
        return 0, (time.perf_counter() - inicio) * 1000, b""


def percentil(ordenados, p):
    return ordenados[min(len(ordenados) - 1, int(len(ordenados) * p))]


execucao = uuid.uuid4().hex[:8]
ids = []
for n in range(COLABORADORES):
    status, _, corpo = chamar("POST", "/colaboradores", {
        "name": f"Carga {n}", "email": f"carga-{execucao}-{n}@teste.local", "cargo": "Teste", "area": "RNF01"})
    if status != 201:
        sys.exit(f"nao foi possivel criar colaboradores em {BASE}: status {status}")
    ids.append(json.loads(corpo)["id"])
print(f"{COLABORADORES} colaboradores de teste criados (execucao {execucao})")

fim_da_rampa = time.monotonic() + RAMPA
fim = fim_da_rampa + SEGUNDOS
trava = threading.Lock()
amostras = []  # (latencia_ms, status, degraded)


def usuario(indice):
    # Entrada escalonada ao longo da rampa: os usuarios nao chegam todos no mesmo instante.
    time.sleep(RAMPA * indice / USUARIOS)
    aleatorio = random.Random(indice)
    while time.monotonic() < fim:
        iniciada = time.monotonic()
        status, ms, corpo = chamar("POST", f"/colaboradores/{aleatorio.choice(ids)}/avaliacoes", {
            "anosExperiencia": aleatorio.randint(0, 30),
            "notas": {nome: aleatorio.randint(1, 5) for nome in ("tecnica", "comunicacao", "colaboracao", "autonomia")},
        })
        if iniciada >= fim_da_rampa:
            degraded = status == 201 and json.loads(corpo).get("degraded", False)
            with trava:
                amostras.append((ms, status, degraded))
        if PENSAR:
            time.sleep(aleatorio.uniform(0.5 * PENSAR, 1.5 * PENSAR))


print(f"{USUARIOS} usuarios, rampa de {RAMPA} s, {SEGUNDOS} s de medicao, pausa media de {PENSAR} s, base {BASE}")
with cf.ThreadPoolExecutor(USUARIOS) as pool:
    list(pool.map(usuario, range(USUARIOS)))

if not amostras:
    sys.exit("nenhuma requisicao medida")
latencias = sorted(ms for ms, _, _ in amostras)
erros = {}
for _, status, _ in amostras:
    if status != 201:
        erros[status] = erros.get(status, 0) + 1
degradadas = sum(1 for _, _, degraded in amostras if degraded)
p95 = percentil(latencias, 0.95)

print(f"{len(amostras)} classificacoes medidas, {len(amostras) / SEGUNDOS:.0f} req/s")
print(f"latencia: mediana {statistics.median(latencias):.0f} ms, p95 {p95:.0f} ms, "
      f"p99 {percentil(latencias, 0.99):.0f} ms, maxima {latencias[-1]:.0f} ms")
print(f"erros: {sum(erros.values())} {erros or ''}".rstrip())
print(f"modo degradado: {degradadas} ({100 * degradadas / len(amostras):.1f}%)")
passou = p95 <= META_MS and not erros
print(f"RNF01 (p95 <= {META_MS} ms, sem erros): {'PASSOU' if passou else 'FALHOU'}")
sys.exit(0 if passou else 1)
