# Same Node patch in every stage; the major line matches frontend/.nvmrc (24).
ARG NODE_IMAGE=node:24.24.0-alpine3.24

# ---- deps: install packages exactly as locked in package-lock.json ----
FROM ${NODE_IMAGE} AS deps
RUN apk add --no-cache libc6-compat
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci

# ---- builder: next build with output "standalone" ----
FROM ${NODE_IMAGE} AS builder
WORKDIR /app
ENV NEXT_TELEMETRY_DISABLED=1

# NEXT_PUBLIC_* values are inlined into the browser bundle at build time, so the API address is a
# build argument. It is public, not a secret. The default is relative: the production Nginx (T-092)
# sends /api/** to the backend on the same domain.
ARG NEXT_PUBLIC_API_URL=/api/v1
ENV NEXT_PUBLIC_API_URL=${NEXT_PUBLIC_API_URL}

COPY --from=deps /app/node_modules ./node_modules
COPY . .
RUN npm run build

# ---- runner: standalone server only, unprivileged user ----
FROM ${NODE_IMAGE} AS runner
WORKDIR /app
ENV NODE_ENV=production \
	NEXT_TELEMETRY_DISABLED=1 \
	HOSTNAME=0.0.0.0 \
	PORT=3000

# Fixed UID/GID; application files stay owned by root and are read-only for this user.
RUN addgroup -g 1001 -S nodejs \
	&& adduser -u 1001 -S -G nodejs -H -s /sbin/nologin nextjs

# The standalone output has no static assets: copy them next to server.js.
# There is no public/ folder in this project, so nothing to copy from it.
COPY --from=builder /app/.next/standalone ./
COPY --from=builder /app/.next/static ./.next/static
# Only the Next.js runtime cache is writable for the app user; the code stays read-only.
RUN mkdir -p .next/cache && chown nextjs:nodejs .next/cache

USER 1001:1001
EXPOSE 3000

# busybox wget exits non-zero on any HTTP error; /login is a public page.
HEALTHCHECK --interval=30s --timeout=5s --start-period=20s --retries=3 \
	CMD wget -q -T 3 -O /dev/null http://127.0.0.1:3000/login || exit 1

# Runtime secrets are not needed: the browser talks to the API, the server does not.
CMD ["node", "server.js"]
