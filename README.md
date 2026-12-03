# Quadrapp Backend

RESTful API of Quadrapp, built as a modular monolith with Spring Boot: one module per bounded context.

## Requirements

- JDK 25
- PostgreSQL 16 or later
- Docker is optional: the integration tests can also run on a local PostgreSQL (see [Tests](#tests))

## Run locally

The `dev` profile is required for now: the OTP store and the sensing adapters only have in-memory implementations in that profile.

```bash
export DB_URL=jdbc:postgresql://localhost:5432/quadrapp
export DB_USERNAME=postgres
export DB_PASSWORD=<password>
export JWT_SECRET_BASE64=<base64 key, at least 32 bytes>
export OTP_HASH_PEPPER_BASE64=<base64 value>
export SPRING_PROFILES_ACTIVE=dev
./mvnw spring-boot:run
```

Without a mail server, set `MAIL_DELIVERY=log` (dev profile only): the access codes and invitations are written to the log as `[DEV MAIL]` instead of being sent.

Optional variables: `MAIL_HOST`, `MAIL_PORT` (Mailpit on `127.0.0.1:1025` by default), `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `INVITATION_URL_BASE` and `CORS_ALLOWED_ORIGINS` (comma-separated browser origins allowed by CORS; default `http://localhost:4200,http://localhost:5173`).

### Sensor readings

The edge gateways send their readings over HTTP, with no broker: `POST /api/v1/gateway-readings` with the headers `X-Gateway-Id` (hardware id of a registered `GATEWAY`) and `X-Gateway-Key`, and the payload below. An administrator issues the key with `POST /api/v1/devices/{gatewayId}/gateway-keys`; it is shown once, only its SHA-256 is stored (`sensing.devices.api_key_hash`), and a new one replaces it. 200 with the outcome (a repeated `eventId` answers the same), 401 for an unknown gateway or a wrong key, 422 for a reading that can never be processed (also stored in `sensing.rejected_readings`); on 5xx the gateway keeps the reading and retries.

Readings can also arrive through an MQTT 5 broker (for example Eclipse Mosquitto), with the same payload and rules. MQTT is off by default; these optional variables turn it on. The `QUADRAPP_MQTT_*` names bind directly to the properties; the shorter `MQTT_*` names still work.

| Variable | Property | Default | Meaning |
| --- | --- | --- | --- |
| `QUADRAPP_MQTT_ENABLED` (`MQTT_ENABLED`) | `quadrapp.mqtt.enabled` | `false` | Connect to the broker and receive readings |
| `QUADRAPP_MQTT_URL` (`MQTT_URL`) | `quadrapp.mqtt.url` | `tcp://localhost:1883` | Broker URL (`ssl://...` for TLS) |
| `QUADRAPP_MQTT_USERNAME`, `QUADRAPP_MQTT_PASSWORD` (`MQTT_USERNAME`, `MQTT_PASSWORD`) | `quadrapp.mqtt.username`, `quadrapp.mqtt.password` | empty (anonymous) | Backend credential, subscribe only |
| `QUADRAPP_MQTT_CLIENT_ID` (`MQTT_CLIENT_ID`) | `quadrapp.mqtt.client-id` | empty (random id, clean session) | Unique and stable per replica; see below |
| `QUADRAPP_MQTT_SHARED_GROUP` (`MQTT_SHARED_GROUP`) | `quadrapp.mqtt.shared-group` | `sensing` | Shared subscription group: replicas in one group receive each reading once |
| `QUADRAPP_MQTT_RETRY_BACKOFF` (`MQTT_RETRY_BACKOFF`) | `quadrapp.mqtt.retry-backoff` | `200ms` | Pause before the first retry of a failing reading |

Set `QUADRAPP_MQTT_CLIENT_ID` in production, with a different, stable value per replica (for example `quadrapp-backend-1`, `quadrapp-backend-2`). The backend then keeps a persistent session (1 hour), so readings published while a replica restarts wait for it instead of being lost. There is no fixed default because two replicas with the same id disconnect each other, and an id that changes on every start leaves sessions behind that keep receiving their share of readings until they expire. With no id the backend uses a random one and a clean session: safe for any number of replicas, but a reading in flight during a disconnection can be lost.

Gateways publish with QoS 1 on `quadrapp/{institutionId}/{gatewayHardwareId}/readings`; the backend subscribes to `$share/<group>/quadrapp/+/+/readings`. The broker must only let each gateway publish under its own prefix, because the backend trusts the topic as the gateway identity. Payload:

```json
{"eventId":"8f0d5c0e-3b1a-4d7e-9a35-2f8b1c7e4a10","sensorId":"sensor-0342","kind":"SPACE","state":"OCCUPIED","ts":"2026-10-09T13:05:12.200Z","battery":82,"rssi":-71}
```

`kind` is `SPACE` (with `state` `FREE` or `OCCUPIED`), `PASS` (with `direction` `IN` or `OUT`) or `HEARTBEAT`; `battery` (0-100) and `rssi` are optional. A message is acknowledged only after it was processed. Malformed messages, readings whose topic does not match the device, and readings that still fail after 3 retries are stored in `sensing.rejected_readings` and acknowledged. If a reading can be neither processed nor stored (for example while the database is down), the backend keeps trying that reading, waiting longer each round up to 30 seconds, and the next readings wait behind it; ingestion resumes on its own when the database is back. A message is never left unacknowledged, because Mosquitto stops delivering after 20 unacknowledged messages and only redelivers them on a new connection. A rejection that can never be stored (a data error, not an outage) is logged and acknowledged; NUL characters in payloads are stored escaped.

### Demo data and simulated sensors

`tools/docker-compose.dev.yml` starts Mailpit and a local Mosquitto (anonymous, development only). `tools/seed/seed.py` creates a demo institution, parking lot and devices through the API, and `tools/simulator/simulator.py` publishes their readings over MQTT. The first platform administrator has to be inserted once with SQL; see [tools/seed/README.md](tools/seed/README.md) and [tools/simulator/README.md](tools/simulator/README.md).

## Database

Each bounded context owns a PostgreSQL schema, with no foreign keys between schemas:

| Module | Schema | Migrations |
| --- | --- | --- |
| IAM | `iam` | `src/main/resources/db/migration/iam` |
| Parking Configuration | `configuration` | `src/main/resources/db/migration/configuration` |
| Parking Sensing | `sensing` | `src/main/resources/db/migration/sensing` |
| Occupancy | `occupancy` | `src/main/resources/db/migration/occupancy` |
| Prediction | `prediction` | `src/main/resources/db/migration/prediction` |
| Notifications | `notifications` | `src/main/resources/db/migration/notifications` |
| Shared infrastructure (event publication registry, ShedLock) | `shared` | `src/main/resources/db/migration/shared` |

- Tables are created only by Flyway. Every module runs its own migration and keeps its own `flyway_schema_history` inside its schema (`ModuleSchemaMigrations`).
- Hibernate runs with `ddl-auto=validate`: it checks the JPA mappings against the migrated schema and never changes it.
- To change a table, add a new file `V<n>__<description>.sql` to the module's folder. Never edit a migration that was already applied.
- Each JPA entity declares its module schema in `@Table(schema = "...")`, and native SQL names the schema of every table it uses, because Hibernate validation does not check native queries.
- Upgrade path: a database created before module schemas keeps its tables in `public`. On startup they are moved, with their data, into the module schema and Flyway baselines it at version 1. If only some of a module's tables exist in `public`, or they exist in both schemas, the application refuses to start and names the tables. Every startup also drops any foreign key between a module schema and another schema (CON-02), so a database created with an old hand-written script ends with none.
- A new module adds its schema folder and a `FlywayMigrationInitializer` bean built with `ModuleSchemaMigrations.forSchema(...)`.

## Modules and events

- Module boundaries are checked by Spring Modulith (`ModularityTest`, `ApplicationModules.verify()`): a module may only use another module's `interfaces.acl` facade and its published events (`domain.model.events`). `shared` is an open module.
- Modules publish domain events as Spring application events and consume them with `@ApplicationModuleListener`, which runs after the publishing transaction commits, in a new transaction and on another thread.
- The JDBC event publication registry (`shared.event_publication`) stores each event in the same transaction that produced it (transactional outbox). Nothing is republished on restart (`spring.modulith.events.republish-outstanding-events-on-restart=false`): every redelivery goes through the retry job below and its attempt limit. A publication can still be delivered more than once, so listeners must drop duplicates (for example by `eventId`).
- A publication whose listener failed is delivered again every minute by `EventPublicationMaintenance`, up to `quadrapp.events.retry.max-attempts` deliveries (5); after that it stays FAILED and is logged. A publication a stopped replica left waiting, in progress or resubmitted becomes FAILED after 10 minutes (`spring.modulith.events.staleness.published`, `.processing` and `.resubmitted`; the same job applies them) and is then retried within the same limit. Completed publications are deleted after `quadrapp.events.completed-retention` (7 days). Two replicas delivering the same event at once do not fail: the second one is dropped as a duplicate.
- The backend runs as several replicas, so every `@Scheduled` job must also carry `@SchedulerLock` (ShedLock, table `shared.shedlock`): only one replica runs each execution. `quadrapp.scheduling.enabled=false` turns every scheduled job off (tests use it to call a job directly without a scheduled run racing it).

## REST conventions

- IAM and Parking Configuration creations answer 201 with the `Location` of the created resource (for example `POST /api/v1/parking-lots` → `Location: /api/v1/parking-lots/{id}`); errors use 400, 401, 403, 404, 409 or 422 with the module's error body.
- `PATCH /api/v1/iam/users/{userId}` `{"role": "ADMIN" | "OPERATOR"}` changes a user's role (administrators of its institution and platform administrators; 403 for other roles, 404 for a user of another institution) and revokes its refresh tokens, so its next sign-in carries the new role. Notification preferences live only in Notifications (`/api/v1/notification-preferences`). `POST /api/v1/iam/invitation-acceptances` answers 201.

## Parking Configuration: lots, accesses and layout

- `PATCH /api/v1/parking-lots/{parkingLotId}` changes only the fields sent (name, address, location, hours and the operating settings, with the registration ranges); `PATCH /api/v1/accesses/{accessId}` changes `name`, `type` or `flowCountingEnabled`. Both are for administrators: 403 for other roles, 404 for another institution, 409 for a repeated name.
- `GET /api/v1/parking-lots/{parkingLotId}/layout` (any user of the institution, drivers included): zones, levels, active spaces (`x`, `y`, no status) and accesses with `layoutVersion`, which is also the `ETag`; 304 when `If-None-Match` holds it.
- `POST /api/v1/parking-lots/{parkingLotId}/layout/publications` (administrators) advances `layoutVersion` atomically and sets `publishedAt`: 201 with the layout, its `Location` and the new `ETag`; 422 when the layout has no active space. The layout is read from the current configuration; there are no stored snapshots per version yet.

## Parking Configuration: campus events

- `POST /api/v1/calendar-events` schedules an event and `PATCH /api/v1/calendar-events/{id}` with `{"status": "CANCELLED"}` cancels it (US35, scenario 3): 200 with the cancelled event (`cancelledAt` set; the event is kept), 400 for any other status, 409 if it was already cancelled, 404 for a missing event or one of another institution, 403 without the institution write permission. A cancelled event is not scheduled again; register a new one.
- Published events (`parkingconfiguration.domain.model.events`), stored in the same transaction as the change: `CampusEventProvided` (campusEventId, tenantId, parkingLotId, startAt, endAt, impact) and `CampusEventCancelled` (same fields without impact). A null `parkingLotId` means every parking lot of the institution.
- `ParkingConfigurationContextFacade.activeParkingLotIds()` and `predictionProfileOf(lotId, from, to)` are internal reads for system jobs and listeners (they do not check the caller) and never back a REST endpoint.

## Occupancy

- Occupancy owns the state of every space (`occupancy.space_occupancy`: FREE, OCCUPIED or UNKNOWN with its reason) and of every parking lot (`occupancy.lot_occupancy`: counts of the active spaces and the low-availability condition). Both tables use optimistic locking (`version`), and every write locks the parking lot row first, so detections of one lot are applied one at a time.
- Space states change only with the Parking Sensing events (`SensingEventListener`). A detection already applied (same `eventId`) or not after the last applied one changes nothing; an inactive space never changes state and is not counted; a new space starts UNKNOWN. Events that can never apply (unknown parking lot, another institution, a space or access outside the layout) are logged and dropped instead of failing forever.
- The layout comes only from the Parking Configuration facade (`ParkingConfigurationContextFacade.layoutOf`), never from SQL on the `configuration` schema. Occupancy copies it the first time it sees a parking lot, again when the copy is older than `quadrapp.occupancy.layout-max-age` (default `PT1M`), and when a detection names a space or access the copy does not have yet. Occupancy no longer writes the space status into Parking Configuration.
- Low availability starts when the free share of the known spaces (free over free plus occupied; UNKNOWN spaces are left out) falls below the lot's `lowAvailabilityPct` (5-30 %, 10 % by default, set when registering the parking lot) and ends when it rises above that value plus 5 points. With no known space (all UNKNOWN) the condition does not change. Every space of a deactivated parking lot is treated as inactive: it is not counted and never changes state.
- Published events (`occupancy.domain.model.events`): `SpaceMarkedOccupied`, `SpaceMarkedFree`, `SpaceMarkedUnknown` (with `tenantId`), `LowAvailabilityStarted` and `LowAvailabilityEnded`.
- History (`OccupancySchedulers`, each job with ShedLock): one snapshot per zone every minute, kept 8 weeks (the window of the Prediction fallback); vehicle passages (`occupancy.vehicle_passages`) and the deduplication log of sensor events are kept 7 days. An hourly job deletes older rows.
- Prediction reads that history only through the facade: `lotOccupancyAt(lotId, at, tolerance)` (lot totals of the snapshot closest to a moment) and `weeklySlotAverage(lotId, slotStart, slotLength, weeks)` (average occupancy of the same weekday and slot over up to 8 past weeks, with how many weeks had data). Both are bounded queries on the `(parking_lot_id, taken_at)` index; occupancy is occupied / (free + occupied), so unknown spaces never count.
- REST: `GET /api/v1/parking-lots/{id}/occupancy`, `GET /api/v1/zones/{id}/occupancy`, `GET /api/v1/levels/{id}/occupancy` and `GET /api/v1/zones/{id}/occupancy-snapshots`. Snapshots are recorded only by the system (no client `POST`); the flow of entries and exits is part of the parking lot overview.
- `GET /api/v1/parking-lots/{id}/space-statuses`: one entry per active space, ordered by `spaceId`, with `spaceId`, `zoneId`, `levelId`, `status` (FREE, OCCUPIED or UNKNOWN), `unknownReason` (only when UNKNOWN), `statusSince` and `lastDetectedAt` (null until the first detection), to overlay on the layout. Any user of the lot's institution can read it, drivers included.
- A resource of another institution answers 404 with the same message as a missing one. Without `from` and `to`, the snapshot history covers the last 24 hours.

### Real-time occupancy (STOMP)

- Endpoint `/ws` (STOMP over WebSocket). The CONNECT frame (or the STOMP 1.2 `STOMP` frame) must carry `Authorization: Bearer <access token>`, the same token as the REST API.
- Subscribe to `/topic/parking-lots/{lotId}/occupancy`; only parking lots of the user's institution are allowed, and only while the session's access token has not expired (a client reconnects with a new token). A refused frame closes the session with an ERROR frame that names the reason.
- Each message holds the zone and parking lot counts, `lowAvailability`, `consolidatedAt` and the spaces of the zone that changed. A quiet zone is sent at once; during a burst (for example a gateway replaying its buffer) at most the last state of each zone is sent per second. Changes may arrive out of order; the zone counts always come from the newest one (highest parking lot version) and a space never goes back to an older state.
- Allowed browser origins: `quadrapp.realtime.allowed-origins` (default `*`; the token, not a cookie, authenticates). The broker is in memory, so each replica delivers the changes it processed to its own clients.

## Prediction & Advisory

- Forecasts are generated in runs. `ForecastScheduler` runs every 5 minutes (ShedLock `forecast-runs`) for every active parking lot; registering or cancelling a campus event that overlaps the next 60 minutes regenerates the forecasts of the affected lots (`CampusEventListener`, trigger `CAMPUS_EVENT`). Each forecast stores `runId`, `runSlot` (start of the 5-minute slot) and `trigger` (`SCHEDULED` or `CAMPUS_EVENT`; null for forecasts saved before runs existed). The database allows one forecast per lot, horizon and run, and one `SCHEDULED` run per lot, horizon and slot, so two replicas never save the same run. A daily job (ShedLock `forecast-purge`) deletes forecasts older than 7 days.
- Model (D2, D8): the model is trained in Python and exported to ONNX; the backend runs it in process with ONNX Runtime for Java (`com.microsoft.onnxruntime:onnxruntime`, which ships the linux-x64 and linux-aarch64 native libraries). Put `model-vN.onnx` and its metadata `model-vN.json` in `quadrapp.prediction.model.directory` (env `PREDICTION_MODEL_DIR`; empty by default). The highest N with both files is used, and the directory is checked again every `quadrapp.prediction.model.reload-interval` (default `PT1M`), so a new version loads without a restart. Metadata: `version` (stored as `modelVersion`), `features` (input order, any of `occupancy_pct`, `minute_of_day`, `day_of_week`, `campus_event`; the time features use `quadrapp.prediction.time-zone`, default `America/Lima`), `outputs` (output name per horizon `15`, `30`, `45`, `60`; each `[N, 1]` float) and `maeByHorizon`. Confidence = `1 - MAE / 25` clamped to [0, 1]; level HIGH from 0.8, MEDIUM from 0.5. A test model and the script that generated it are in `src/test/resources/prediction/model`.
- Fallback (rule 6), with method `FALLBACK` and confidence LOW, when no model is loaded, it fails, it does not return a horizon or every space is UNKNOWN: the average occupancy of the same weekday and 15-minute slot over the last 8 weeks (Occupancy's minute snapshots, `modelVersion` `weekly-slot-average-v1`); with less than 2 weeks of history for that slot, the current occupancy (`persistence-v1`). With no history and no known space no forecast is generated. Prediction never calls Analytics.
- Evaluation (every minute, ShedLock `forecast-evaluation`): a forecast is compared with the lot snapshot closest to its `targetAt` (within 5 minutes), each one in its own transaction. One that cannot be observed (no snapshot, no known space) or whose evaluation fails is marked evaluated without an observation, so it never blocks the queue.
- REST: `GET /api/v1/parking-lots/{id}/forecasts?horizon=` (latest run; `horizon` 15, 30, 45 or 60 keeps only that one, any other value is 400). Forecasts are generated only by the system, so there is no client `POST`, and model accuracy is read from `GET /api/v1/analytics/prediction-accuracy`. Forecast responses carry `runId`, `runSlot` and `trigger`; `modelVersion` names the model or fallback.
- `GET /api/v1/parking-lots/{id}/forecasts/next-availability` (US36): with no free space (unknown spaces never count) and exits in the lot's flow window, `available: true` with `minMinutes` and `maxMinutes` (window / exits, widened by the advisory policy's `rangeSpread`, at least 1 minute); otherwise `available: false` with `reason` `HAS_FREE_SPACES` or `NO_EXITS`. Always with `serverTime`; nothing is stored.
- `POST /api/v1/arrival-advices` with exactly `{"lotId": 7, "etaMinutes": 20}` (integer 0 to 120; any other field is 400) returns `etaMinutes`, `probabilityOfSpace`, `category` (HIGH, LIMITED, LOW), `confidence` (`value`, `level`), `horizonUsed`, `generatedAt` and `serverTime`. It uses the smallest valid horizon that covers the ETA (otherwise the longest, one confidence level lower); a FALLBACK forecast gives LOW confidence and at most LIMITED. Nothing is stored. 404 for a lot of another institution or when no forecast is valid.
- STOMP: after each run, `/topic/parking-lots/{lotId}/forecasts` receives `parkingLotId`, `runId`, `trigger`, `generatedAt` and the forecasts of the run (same `/ws` endpoint, token and lot check as the occupancy topic).

## Notifications

- Owns the alert subscriptions, the notification preferences, the staff alert rules of each parking lot, the push tokens of the devices and the delivery log (`notifications` schema). Subscriptions and preferences act on the authenticated user only.
- `GET/POST /api/v1/notification-subscriptions` (`POST` answers 201 with `Location`) and `DELETE /{id}` (permanent, 204 also when missing). A subscription is not edited: delete it and create it again. Body of `POST`: `{"lotId": 4, "days": [1, 3], "from": "07:00", "to": "09:00"}`: ISO weekdays (1 = Monday), Lima time, `to` after `from`. 400 with `errors` per field, 404 for a parking lot of another institution, 409 with `errors.slot` for an identical active subscription (also enforced by a partial unique index).
- `GET/PUT /api/v1/notification-preferences`: `pushEnabled`, `saturationAlerts`, `lowArrivalAlerts`, `staleDataAlerts`, `eventAlerts` and `locale` (`en-US` or `es-419`). `PUT` replaces every field. Until saved, `GET` answers the defaults (all on except `eventAlerts`) in the user's IAM language. They replace the older `PUT /api/v1/iam/users/{id}/notification-preferences`, which IAM still keeps and the alerts no longer read.
- `GET/PUT /api/v1/parking-lots/{id}/notification-rules` (US40, `ADMIN` of the lot's institution; 403 for other roles, 404 for a lot of another institution): one rule per staff alert type (`LIMITED_AVAILABILITY`, `STALE_DATA`) with `enabled` and `minIntervalMinutes` (0 to 1440). Body of `PUT`: `{"rules": [{"alertType": "STALE_DATA", "enabled": true, "minIntervalMinutes": 15}]}`; it replaces the whole set, and a type left out goes back to the default (on, no minimum interval). 400 with `errors` per field. The low availability threshold stays an operating setting of the parking lot. No staff alert is sent yet; the rules are stored for them.
- `POST /api/v1/device-tokens` `{token, platform: ANDROID|IOS|WEB}` (204, idempotent; a token of another user moves to the current one) and `DELETE /api/v1/device-tokens/{token}` (204, idempotent), meant to be **public** so the app can delete it after signing out (the token is the device secret).
- Alerts (`AlertEventListener`, `@ApplicationModuleListener`):
  - `SaturationForecasted` (Prediction, published in the transaction of a forecast run that expects saturation) → `SATURATION` for each active subscription whose slot contains the expected time (US23, scenario 1).
  - `LowArrivalAdviceIssued` (Prediction, when `POST /arrival-advices` answers category LOW) → `LOW_ARRIVAL` to that user (US23, scenario 2).
  - `CampusEventProvided` (Parking Configuration) → `CAMPUS_EVENT` to the subscribers whose slot overlaps the event.
  - A user with `pushEnabled` off, or that kind of alert off, keeps the subscriptions and receives nothing (US23, scenario 3). Each condition is recorded once in `notifications.alert_deliveries` (unique per user): a saturation once per subscription and day, a LOW advice once per lot and quarter of an hour, a campus event once (scenario 4). The log is purged after 30 days (ShedLock `alert-delivery-purge`).
  - Push messages carry `data: {type, lotId}`. A token the provider rejects is marked invalid and never used again (TS12, scenario 3). The only provider for now is `LoggingPushNotificationAdapter`, which logs the alert (token id only, never the token); a Firebase Cloud Messaging adapter of `PushNotificationPort` replaces it without other changes. `staleDataAlerts` is stored but no alert of that kind exists yet.

## Device health

- Each report stores the last communication and, when sent, the battery. Below the lot's `lowBatteryThresholdPct` the device is `LOW_BATTERY` and a `LOW_BATTERY` incident opens (TS10, scenario 3).
- `DeviceHealthScheduler` (every 30 s, ShedLock `device-health-monitor`) marks `UNREACHABLE` every device silent for its report interval plus `quadrapp.sensing.silence-grace`, opens a `NO_HEARTBEAT` incident and publishes `SensorBecameUnreachable`; Occupancy turns the space UNKNOWN (`GATEWAY_OFFLINE` or `SENSOR_FAULT`). The next report makes the device reachable again, and its space changes once its state is confirmed again (TS10, scenario 2). Incidents stay open until an administrator resolves them.
- `GET /api/v1/devices/health?parkingLotId=` (staff; 403 for drivers): `serverTime` and status, battery, last report, report interval and space label of each device.
- `POST /api/v1/devices/{id}/replacements` `{hardwareId, firmwareVersion}`: retires the device (`replacedBy`) and registers the one that inherits its space or access; the sensors of a replaced gateway move to the new one.

## Console

- `GET /api/v1/parking-lots/{id}/overview` (ADMIN, OPERATOR; TS02, TS17, US29), the read model of the operation view: composes capacity, free, occupied, unknown, `flow` (entries and exits of the lot's flow window), `saturation` (`expectedAt`, `pct`) and freshness. `consolidatedAt` is the last sensor report; `stale` when none arrived within `staleAfterSeconds`. A section that cannot be read comes null and named in `unavailable`.

## Platform

Role `PLATFORM_ADMIN` only (403 for the rest). Composes the other modules and owns no data.

- `GET /api/v1/iam/institutions?search=&status=`, `POST /api/v1/iam/institutions/onboardings` `{name, domains, adminEmail}` (institution, verified domains and first administrator's invitation, all or nothing) and `PATCH /api/v1/iam/institutions/{id}` `{name, active}`. `status` is `ONBOARDING` until an administrator accepts.
- `GET /api/v1/platform/overview`, `GET /api/v1/platform/institutions/{id}` and `GET /api/v1/platform/devices?institutionId=&parkingLotId=&type=&status=&search=&page=&size=`.
- The platform administrator can also register, assign, replace and decommission devices of any parking lot (`/api/v1/devices`).

## Analytics

- Conformist of Occupancy and Prediction: it computes on request from the minute snapshots Occupancy keeps (8 weeks) and the evaluated forecasts Prediction keeps (7 days) through their facades, and stores nothing. Only `ADMIN`, `OPERATOR` and `PLATFORM_ADMIN` may read it (403 for drivers); a parking lot or zone of another institution answers 404. `from` and `to` are ISO-8601 instants; 400 when `from` is not before `to` or the period exceeds 93 days. Local times use `quadrapp.analytics.time-zone` (default: the prediction time zone, `America/Lima`).
- `GET /api/v1/analytics/occupancy?parkingLotId=&from=&to=&zoneId=&granularity=HOUR|DAY` (US21, TS11): average and peak occupancy (occupied / known spaces) per local hour or day, for the lot or one zone; `hasData: false` when the period has no record.
- `GET /api/v1/analytics/peak-hours?parkingLotId=&from=&to=` (US22): the 5 busiest weekday-hour slots and the full weekday-hour `profile` to compare them; `sufficientData: false` (empty lists) with fewer than 3 days of data.
- `GET /api/v1/analytics/demand-patterns?parkingLotId=&from=&to=&zoneId=`: average occupancy per weekday and local hour of the period, for the lot or one zone, each pattern with the days it had data; `patterns` is empty when the period has no record.
- `GET /api/v1/analytics/prediction-accuracy?parkingLotId=&from=&to=` (US34, TS11 scenario 3): per model version and horizon, the mean absolute error in percentage points and the share of forecasts within the lot's `accuracyMarginPct`; `computable: false` when no forecast of the period was compared.

## Tests

```bash
./mvnw test
```

Without Docker, point the tests at a PostgreSQL whose user can create databases; each context uses its own new database, dropped at the end. The tests that need a real Mosquitto or an old PostgreSQL schema are skipped.

```bash
QUADRAPP_TEST_DB_URL=jdbc:postgresql://localhost:5432/ QUADRAPP_TEST_DB_USERNAME=postgres QUADRAPP_TEST_DB_PASSWORD=<password> ./mvnw test
```

The integration tests start the whole application against an empty PostgreSQL in Docker (or that one) and check that every module migrates into its own schema.

### Acceptance tests (BDD)

The acceptance criteria of the user stories are Gherkin features (in Spanish, as written in the report) under `src/test/resources/features/<module>/`, one file per story and tagged with its id (`@US16`, `@US17`, ...). Cucumber runs them inside `./mvnw test` through `CucumberAcceptanceTest`, with the step definitions in `src/test/java/com/upc/quadrapp/acceptance/`; the steps call the real REST API on the same PostgreSQL test setup as the integration tests.

```bash
./mvnw test -Dtest=CucumberAcceptanceTest                                # only the acceptance scenarios
./mvnw test -Dtest=CucumberAcceptanceTest -Dcucumber.filter.tags=@US16   # only one story
```

## Container image

```bash
docker build -t quadrapp-backend .
```

The `Dockerfile` builds the jar with the Maven wrapper on a JDK 25 image (tests are skipped there) and runs it on a JRE 25 image as a non-root user, with the same environment variables as [Run locally](#run-locally). The project has no Spring Boot Actuator, so the image health check requests `/v3/api-docs` and expects `200`.

## Deployment

The prototype runs on one EC2 instance with Docker Compose (Caddy, the backend, Mosquitto and PostgreSQL). Files, scripts and the step-by-step guide are in [`deploy/`](deploy/README.md).
