FROM node:20-alpine
WORKDIR /app
COPY server/package.json ./
RUN npm install --omit=dev
COPY server/ .
ENV PORT=10000
EXPOSE 10000
CMD ["node", "server.js"]
