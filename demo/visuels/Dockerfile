# Images de la démonstration (portraits dessinés, logos, visuels d'événements, photos libres recadrées) : Pillow.
# Mêmes instructions qu'à la première construction : Docker réutilise la couche Pillow déjà en cache.
FROM python:3.12-slim-bookworm
RUN pip install --no-cache-dir pillow==11.0.0 && python -c "import PIL; print(PIL.__version__)"
ENV PYTHONDONTWRITEBYTECODE=1
CMD ["bash", "/demo/visuels/generer.sh"]
