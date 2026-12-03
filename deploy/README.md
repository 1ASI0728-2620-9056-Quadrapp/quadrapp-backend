# Quadrapp deployment

One EC2 instance (`t4g.small`, arm64, Ubuntu 24.04) runs the whole prototype with Docker Compose. The full configuration (AWS resources, security group, secrets, pipeline and costs) is documented in the project report, section 7.1.4.

```
Internet ──443──▶ caddy ──▶ backend:8080 ──▶ postgres:5432
         └─8883─▶ mosquitto (TLS) ◀── backend (plain 1883, Docker network only)
```

| Service | Image | Published | Memory limit |
| --- | --- | --- | --- |
| `caddy` | `caddy:2.11-alpine` | 443/tcp | 128 MB |
| `backend` | `ghcr.io/1asi0728-2620-9056-quadrapp/quadrapp-backend:<BACKEND_TAG>` | none | 896 MB |
| `mosquitto` | `eclipse-mosquitto:2.1-alpine` | 8883/tcp | 128 MB |
| `postgres` | `postgres:16-alpine` | none | 512 MB |

Limits of this first version: one backend instance with `SPRING_PROFILES_ACTIVE=dev` (the OTP store and the sensing state live in memory, so a restart forgets pending codes), no Redis, and a single point of failure.

## Deploy

Every push to `main` deploys by itself (`.github/workflows/backend-image.yml`): tests, a multi-platform image `sha-<7 chars>` in GHCR, then GitHub OIDC → AWS role `quadrapp-github-deploy` → SSM command on the instance, which runs `scripts/deploy.sh sha-<7 chars>`:

1. writes the `SecureString` parameters under `/quadrapp/prod/` into `.env`;
2. pulls the image (a failed pull changes nothing) and runs `docker compose up -d`;
3. waits up to 180 s for `https://<API_DOMAIN>/v3/api-docs` = 200, otherwise puts the previous image back and the job fails.

`develop` only builds its image. Redeploy the current `main` with Actions → backend-image → Run workflow on `main`.

- The role trusts only `repo:1ASI0728-2620-9056-Quadrapp@328915374/quadrapp-backend@1450555298:ref:refs/heads/main` (immutable ids).
- Rollback only reverts the image: Flyway migrations stay applied, so a migration must keep working with the previous version.
- To change a secret: `aws ssm put-parameter --name /quadrapp/prod/<KEY> --type SecureString --overwrite --value '<value>'`, then redeploy. Editing `.env` alone is overwritten on the next deploy.

By hand on the instance (the checkout stays detached at the last deployed commit):

```bash
cd ~/quadrapp-backend && git fetch && git checkout <commit>
sudo deploy/scripts/deploy.sh sha-<7 chars>    # or develop, main, a git tag
```

## First setup of a new instance

1. Install Docker Engine with the Compose plugin and the AWS CLI v2, add 2 GB of swap, and clone this repository.
2. `cp env.example .env && chmod 600 .env`, then fill it (variables are described in `env.example`).
3. `docker compose up -d caddy` and wait for both certificates (Let's Encrypt, TLS-ALPN on 443).
4. `scripts/init-mqtt.sh` (Mosquitto admin and backend clients), then `docker compose up -d`.
5. Create the first platform administrator with the SQL in `tools/seed/README.md`.

## Operations

| Task | Command (from `deploy/`) |
| --- | --- |
| Gateway credential | `scripts/add-gateway.sh <tenantId> <gatewayId>` (client id and username `gw-<tenantId>-<gatewayId>`, publishes only to `quadrapp/<tenantId>/<gatewayId>/#`); revoke with `scripts/remove-gateway.sh` |
| Backup to S3 (by hand) | `scripts/backup-db.sh`; restore with `scripts/restore-db.sh s3://<bucket>/postgres/<file>.dump` |
| Restart Mosquitto after Caddy renews its certificate | `scripts/renew-mqtt-cert.sh` |
| Logs | `docker compose logs -f --tail=200 backend` (or `caddy`, `mosquitto`) |
| State and memory | `docker compose ps`, `docker stats --no-stream` |
| SQL console | `docker compose exec postgres psql -U quadrapp -d quadrapp` |

## Forecasting model

The backend reads its forecasting model from `/app/models` (`PREDICTION_MODEL_DIR`), a read-only bind mount of `PREDICTION_MODEL_HOST_DIR`. By default that is `../tools/model/out` of this checkout, so every deploy uses the model committed there (`model-v1.onnx` and `model-v1.json`, trained by `tools/model/train.py`) with no extra step.

- The backend loads the highest `model-vN` that has both files and looks for a newer one every minute, so a new model needs no restart. Without a usable model it uses the statistical fallback (forecasts with `modelVersion` `weekly-slot-average-v1` or `persistence-v1`).
- To try a model that is not committed, copy both files to a directory on the instance and point the mount at it (`.env` keeps keys that have no SSM parameter):

  ```bash
  sudo mkdir -p /opt/quadrapp/models
  sudo cp model-v2.onnx model-v2.json /opt/quadrapp/models/    # copy the .json last
  sudo chmod 644 /opt/quadrapp/models/*                        # the container user must read them
  echo 'PREDICTION_MODEL_HOST_DIR=/opt/quadrapp/models' | sudo tee -a .env
  sudo docker compose up -d backend
  ```

  Once the directory is mounted, copying new files is enough: the backend picks them up within a minute.
- Check which model runs: `docker compose logs backend | grep "forecasting model"` (`Loaded forecasting model v1 ...`), or the `modelVersion` of `GET /api/v1/parking-lots/{id}/forecasts`.

## Test the stack on a laptop

Set `TLS_MODE=internal` in a copy of `env.example` (with `API_DOMAIN=api.quadrapp.localhost`, `MQTT_DOMAIN=mqtt.quadrapp.localhost`, other ports and `COMPOSE_PROJECT_NAME`) and run `docker compose --env-file test.env up -d`: Caddy uses its own local CA, so no DNS or open ports are needed.

## Edge gateway (profile `edge`)

The campus edge (`quadrapp-edge`, Python) can run on the same instance: the sensor nodes (Wokwi ESP32) post to `https://EDGE_DOMAIN/api/v1/sensor-readings` with their `X-API-Key`, and the edge publishes to Mosquitto over MQTT inside the Docker network.

1. Clone `quadrapp-edge` next to this repository (or set `EDGE_SOURCE_DIR`).
2. Create its MQTT credential: `scripts/add-gateway.sh <tenantId> <gatewayId>` (for the demo, `1 demo-gw-01`) and put the password in `.env` as `EDGE_MQTT_PASSWORD`.
3. Set `EDGE_DOMAIN` (for example `edge.<ip>.sslip.io`), `EDGE_DEVICE_API_KEY` and `EDGE_ADMIN_API_KEY` in `.env`, and optionally `EDGE_TENANT_ID` / `EDGE_GATEWAY_ID`.
4. `docker compose --profile edge up -d --build edge caddy`, then register the gateway's sensors in the edge (its `/api/v1/devices` admin API, reachable only inside the Docker network: `docker compose exec edge ...`).
5. `docker compose --profile edge up -d edge-emulator` keeps the spaces no Wokwi node covers alive (by default `demo-ss-c1-*`, `demo-ss-c2-*` and `demo-ss-s1-*`; Wokwi nodes 1 and 2 cover `demo-ss-n1-01..08`). Override the list with `EDGE_EMULATOR_SPACES` in `.env`; stop it with `docker compose stop edge-emulator`.
