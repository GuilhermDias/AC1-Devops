"""Troca do modelo em memoria quando o retreino (RF05) publica uma versao nova, sem reiniciar a API.

A verificacao roda numa tarefa de fundo: le o artefato numa thread, fora do loop de eventos, e so entao
troca a referencia em app.state. Requisicoes em andamento terminam com o modelo antigo e nenhuma espera
pela carga, o que preserva o p95 do RNF01.
"""
import asyncio
import logging
from pathlib import Path

from app import modelo

log = logging.getLogger(__name__)


class Recarregador:

    def __init__(self, estado, caminho):
        self.estado = estado
        self.caminho = Path(caminho)
        self.assinatura = self._assinatura()

    def _assinatura(self):
        """Data de modificacao e tamanho: mudam a cada publicar(), que troca o arquivo inteiro."""
        try:
            info = self.caminho.stat()
        except FileNotFoundError:
            return None
        return info.st_mtime_ns, info.st_size

    def verificar(self):
        """Carrega o artefato se ele mudou. Devolve True se trocou o modelo."""
        assinatura = self._assinatura()
        if assinatura is None or assinatura == self.assinatura:
            return False
        # Marca antes de carregar: um artefato invalido nao e relido a cada ciclo, so quando mudar de novo.
        self.assinatura = assinatura
        try:
            novo = modelo.carregar(self.caminho)
        except Exception:
            log.exception("Artefato %s invalido; o modelo %s continua em uso",
                          self.caminho, self.estado.classificador.versao)
            return False
        anterior = self.estado.classificador.versao
        self.estado.classificador = novo
        log.info("Modelo trocado de %s para %s", anterior, novo.versao)
        return True


async def vigiar(recarregador, intervalo):
    """Verifica o artefato a cada `intervalo` segundos, ate a tarefa ser cancelada."""
    while True:
        await asyncio.sleep(intervalo)
        await asyncio.to_thread(recarregador.verificar)
