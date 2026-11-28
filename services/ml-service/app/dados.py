"""RF02: avaliacoes sinteticas para o treino inicial do classificador de competencia.

Nao ha historico real de avaliacoes, e dados pessoais nao entram em bases de treino (contrato do RF01).
Cada colaborador sintetico tem uma habilidade latente entre 0 e 1. As notas, a experiencia e o XP saem
dela com ruido, e o nivel vem de uma pontuacao que pesa mais as notas da avaliacao.
"""
import numpy as np

NIVEIS = ("BASICO", "INTERMEDIARIO", "AVANCADO")
NOTAS = ("tecnica", "comunicacao", "colaboracao", "autonomia")
FEATURES = ("xpTotal", "anosExperiencia", *NOTAS)

# Teto usado na pontuacao: acima disso, mais XP ou mais anos nao mudam o nivel.
XP_TETO = 2000
ANOS_TETO = 15

# Limites entre os niveis na pontuacao de 0 a 1.
LIMITE_INTERMEDIARIO = 0.40
LIMITE_AVANCADO = 0.70


def pontuacao(xp_total, anos_experiencia, notas):
    """Pontuacao de 0 a 1: 60% media das notas, 25% experiencia e 15% XP."""
    media = np.mean(notas, axis=-1)
    return (0.60 * (media - 1) / 4
            + 0.25 * np.minimum(anos_experiencia, ANOS_TETO) / ANOS_TETO
            + 0.15 * np.minimum(xp_total, XP_TETO) / XP_TETO)


def nivel(valor):
    if valor < LIMITE_INTERMEDIARIO:
        return "BASICO"
    if valor < LIMITE_AVANCADO:
        return "INTERMEDIARIO"
    return "AVANCADO"


def gerar(quantidade=3000, semente=42):
    """Devolve (X, y): X com as colunas de FEATURES, y com os nomes dos niveis."""
    rng = np.random.default_rng(semente)
    habilidade = rng.uniform(0, 1, quantidade)

    notas = np.clip(np.rint(1 + 4 * habilidade[:, None] + rng.normal(0, 0.7, (quantidade, len(NOTAS)))), 1, 5)
    anos = np.clip(np.rint(habilidade * 20 + rng.normal(0, 3, quantidade)), 0, 40)
    xp = np.clip(np.rint(habilidade * 2500 + rng.normal(0, 300, quantidade)), 0, 10000)

    # O ruido na pontuacao imita avaliadores diferentes julgando perfis parecidos.
    valores = pontuacao(xp, anos, notas) + rng.normal(0, 0.03, quantidade)
    X = np.column_stack([xp, anos, notas])
    y = np.array([nivel(v) for v in valores])
    return X, y
