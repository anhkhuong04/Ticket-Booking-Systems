FROM node:22.18.0-alpine AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit
COPY . .
ARG VITE_API_URL
RUN test -n "$VITE_API_URL" && npm run build

FROM nginx:alpine
ARG LAK_REVISION
LABEL org.opencontainers.image.revision=$LAK_REVISION
COPY nginx.conf proxy.conf /etc/nginx/
COPY --from=build /src/dist/ /usr/share/nginx/html/
USER nginx
EXPOSE 8443
ENTRYPOINT ["nginx", "-g", "daemon off;"]
