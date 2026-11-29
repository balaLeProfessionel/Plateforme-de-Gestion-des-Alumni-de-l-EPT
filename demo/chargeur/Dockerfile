# Chargeur des données de démonstration : psql et bash viennent de postgres:16-alpine (déjà là pour la base), Node
# est copié de node:24-alpine (déjà là pour le site). Rien n'est téléchargé à la construction.
FROM node:24-alpine AS node

FROM postgres:16-alpine
COPY --from=node /usr/local/bin/node /usr/local/bin/node
WORKDIR /donnees
ENTRYPOINT []
CMD ["bash", "/demo/chargeur/charger.sh"]
