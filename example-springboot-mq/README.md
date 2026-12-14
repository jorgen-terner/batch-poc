# Spring Boot IBM MQ transfer job

Spring Boot 3-applikation på Java 21 som använder Spring Batch för att flytta
meddelanden från en IBM MQ-kö till en annan.

Varje meddelande läses och skrivs i en och samma transaktionsbaserade
JMS-session. Läsning och skrivning bekräftas tillsammans med `session.commit()`.
Misslyckas skrivningen anropas `session.rollback()`, vilket gör att
källmeddelandet blir tillgängligt igen.

## Förutsättningar

- Java 21
- IBM MQ-klientåtkomst
- En queue manager som är åtkomlig via de adresser som anges i failover-listan
- Läsbehörighet till källkön och skrivbehörighet till målkön
- Både käll- och målkö måste finnas på samma queue manager för att få en gemensam
  JMS-transaktion

## IBM MQ-konfiguration

Konfigurationen finns i `application.properties`. Värdena tillhandahålls genom
miljövariabler:

| Miljövariabel | Exempel | Beskrivning |
| --- | --- | --- |
| `IBM_MQ_QUEUE_MANAGER` | `QM1` | Queue manager-namn |
| `IBM_MQ_CHANNEL` | `BATCH.SVRCONN` | Server connection channel |
| `IBM_MQ_CONN_NAME` | `mq-1.svc(1414),mq-2.svc(1414)` | Kommaavgränsad failover-lista |
| `IBM_MQ_USER` | `batch-user` | MQ-användare |
| `IBM_MQ_PASSWORD` | - | MQ-lösenord |
| `IBM_MQ_SOURCE_QUEUE` | `EXAMPLE.IN` | Källkö |
| `IBM_MQ_TARGET_QUEUE` | `EXAMPLE.OUT` | Målkö |
| `IBM_MQ_RECONNECT_TIMEOUT` | `300` | Tid i sekunder för automatisk reconnect |
| `MQ_RECEIVE_TIMEOUT_MS` | `5000` | Väntetid innan en tom kö avslutar jobbet |
| `MQ_MAX_MESSAGES` | `10000` | Max antal meddelanden per körning |

`ibm.mq.connName` provar adresserna i listordning. Alla adresser måste leda
till instanser av samma logiska queue manager. `reconnect=QMGR` aktiverar
automatisk återanslutning till den queue managern.

## Bygg

Från repository-roten:

```bash
./gradlew :example-springboot-mq:build
```

På Windows:

```powershell
.\gradlew.bat :example-springboot-mq:build
```

JAR-filen skapas som
`build/libs/example-springboot-mq.jar` i modulmappen.

## Kör lokalt

Skapa eller ange ett lokalt MQ-lösenord:

```bash
export LOCAL_MQ_PASSWORD='ditt-lösenord'
SPRING_PROFILES_ACTIVE=local ./gradlew :example-springboot-mq:bootRun \
  --args="--run.id=local-1"
```

Körningen avslutas när källkön har varit tom i
`app.mq.receive-timeout-ms` eller när `app.mq.max-messages` har nåtts.

## Container

Bygg från repository-roten eftersom Dockerfilen använder Gradle-wrappern och
settings-filen i roten:

```bash
podman build -f example-springboot-mq/Dockerfile \
  -t example-springboot-mq:local .
```

## OpenShift

Anpassa `k8s/configmap.yaml`, skapa Secret från ett värde som inte checkas in,
och installera sedan Job:

```bash
oc create secret generic example-springboot-mq \
  --from-literal=IBM_MQ_USER=batch-user \
  --from-literal=IBM_MQ_PASSWORD='ersatt-med-hemligt-värde' \
  --dry-run=client -o yaml | oc apply -f -

oc apply -f example-springboot-mq/k8s/configmap.yaml
oc apply -f example-springboot-mq/k8s/job.yaml
```

Exempelfilen `k8s/secret.example.yaml` ska inte användas utan att ersätta
platshållarna.

Jobbet använder ett unikt `run.id` baserat på podnamnet. Detta gör att
Spring Batch känner igen varje Job-körning separat. `backoffLimit` tillåter
omstart om processen misslyckas efter att MQ-klientens reconnect-tid har gått ut.

## Spring Batch-metadata

Exemplet använder H2 i minnet och skapar schemat automatiskt eftersom
`spring.batch.jdbc.initialize-schema=embedded`. Det passar en självständig
demonstration, men metadata överlever inte om en pod startas om.

I produktion bör Spring Batch-JPA/JDBC konfigureras mot en persistent databas och
schemat versionshanteras med exempelvis Flyway eller Liquibase. Sätt då
`SPRING_BATCH_JDBC_INITIALIZE_SCHEMA=never`.
