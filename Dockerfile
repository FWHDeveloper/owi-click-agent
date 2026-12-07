FROM node:22-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build -- --configuration production

FROM nginx:alpine
COPY --from=build /app/dist/owi-click-ui/browser /usr/share/nginx/html
EXPOSE 80

# Overwrite env.js with Kubernetes API_URL before starting Nginx
CMD ["/bin/sh", "-c", "echo \"window.__env = { apiUrl: '${API_URL:-/api}' };\" > /usr/share/nginx/html/assets/env.js && exec nginx -g 'daemon off;'"]

