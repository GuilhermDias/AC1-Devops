"""Treino do modelo inicial. Uso: python -m app.treino [caminho-do-artefato]"""
import sys

from app import modelo


def main(argumentos=None):
    argumentos = sys.argv[1:] if argumentos is None else argumentos
    classificador = modelo.treinar()
    caminho = modelo.publicar(classificador, *argumentos[:1])
    print(f"modelo {classificador.versao} salvo em {caminho}: {classificador.metricas}")
    return caminho


if __name__ == "__main__":
    main()
