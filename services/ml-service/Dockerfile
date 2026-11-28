# Imagem propria do servico de ML: e o que permite publicar e escalar sem tocar no Core.
FROM python:3.12-slim

WORKDIR /srv

# Dependencias em camada separada, reaproveitada enquanto requirements.txt nao mudar.
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY app ./app

# Modelo inicial treinado no build, com semente fixa: a imagem ja sobe com o artefato e o mesmo
# codigo gera sempre o mesmo modelo.
RUN python -m app.treino

# /srv/modelos pertence ao usuario do servico: o retreino (RF05) publica versoes novas nessa pasta, que
# no compose e o volume ml_modelos (o Docker copia o modelo inicial, com o dono, ao criar o volume).
RUN useradd --create-home ml && chown -R ml:ml /srv/modelos
USER ml

EXPOSE 8000

HEALTHCHECK --interval=10s --timeout=2s --retries=3 \
  CMD python -c "import urllib.request; urllib.request.urlopen('http://localhost:8000/health', timeout=1)"

CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
