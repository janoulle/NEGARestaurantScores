# Restaurant scores application

This source uses Java 17.0.21.1+2,
Gradle 9.9.4, Spring Boot 4.2.1 and its matching Spring Cloud 2026.0.1 train.
Use the root wrapper. Nested wrapper commands delegate to the same build.
AWS SDK v2 replaces the retired v1 S3 client. Unused EC2, DynamoDB, Elasticsearch,
old logging/bytecode tools and obsolete automatic publication plugins are removed.
The application now uses Jakarta persistence and the current Spring test APIs.

External S3/Firebase initialization is disabled by default. Enabling
`integrations.enabled` requires explicit existing integration configuration.
Tests must leave it disabled and use synthetic data. No active provider credential is
created or recovered by this change. A parser test generates an ephemeral key
for a nonexistent synthetic account inside the isolated runner only. No live integration, stored record or
application deployment has been verified. Existing raw inputs remain unchanged.

The old CircleCI configuration could publish an image and release to Heroku
when master changed. It is removed from this candidate. New GitHub checks only
validate source and dependencies. Publishing or deploying needs a separate
review of current credentials, costs, access, authentication, data migration,
backup, recovery and external integration behavior. Historical deployment notes
below are preserved for context; they are not the supported execution path.

Sources: [Spring compatibility](https://spring.io/projects/generations/),
[Spring Boot requirements](https://docs.spring.io/spring-boot/system-requirements.html),
[AWS S3 SDK migration](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/migration-s3-client.html).

## Container and database boundary

The image uses the same digest-pinned Temurin 17.0.21.1+2 runtime as the source.
The normal build produces both executable JAR and WAR artifacts.
The image runs as UID 10001, exposes only the application port and accepts the platform's
PORT value as a single JVM property. It removes the old Java 8 image, unauthenticated
debug port, obsolete SSH packages, HTTP package repository and `--allow-untrusted`
installs. No SSH or debug component on an existing machine or service is changed.
The build context allows only packaged application JARs and the Dockerfile.

After a validated build on an authorized disposable runner, create the image with:

```sh
docker build --network=none -f restaurantscores-server/docker/Dockerfile -t restaurantscores-server:local .
```

The hosted check builds the image and verifies its actual JRE version, UID and
absence of the old debug port. It does not start the packaged application or a
database. The old Compose database used `postgres:latest`, which can silently
select an incompatible major version. Compose now refuses to run without an
explicit `RESTAURANTSCORES_POSTGRES_IMAGE` choice. Select a supported exact tag
and digest only after checking the actual database version, backup, restore and
upgrade path. No existing database or volume has been inspected, started,
replaced or migrated. A PostgreSQL upgrade and production deployment remain
separate, unverified operations. This guard does not itself patch a database.
The existing database profiles now validate their schema rather than applying
automatic Hibernate changes. A newer framework must not silently rewrite an
existing database. Explicit migrations and recovery checks need their own review.
The full application test alone uses a disposable in-memory create/drop schema.
The historical SQLite profile is preserved but not supported or tested by this
PostgreSQL-oriented build; no SQLite driver or dialect is claimed to be ready.

## Cache compatibility decision

The workload has 12 heap-only caches of rebuildable database results. Each cache
has a 10,000-entry limit, a 24-hour time-to-live and copied keys/values. The old
configuration uses no disk store. Preserve transaction-aware Spring caching.

| Option | Fit and tradeoff | Decision |
| --- | --- | --- |
| Ehcache 2 and the old Spring adapter | Matches the old configuration, but the adapter is removed from current Spring. | Replace. |
| Ehcache 3 with standard JCache and Spring's adapter | Keeps the cache family, bounded heap, expiry and by-value copies through maintained APIs. No stored-data migration is needed. Eviction details remain provider-owned. | Select Ehcache 3.12.0's Jakarta variant. |
| Caffeine with Spring's adapter | Maintained and suitable for heap caching, but preserving the current copy semantics would require additional application copying logic. | Do not introduce that change during dependency repair. |

Use the provider's XML configuration and Spring's existing JCache factory and
transaction-aware adapter. No custom cache or serialization protocol is added.
Synthetic tests must verify that mutation of an inserted or retrieved list does
not change the stored value. Revisit this choice if the app needs a persistent
cache, measured eviction behavior or non-serializable cached values.

Sources checked for this decision:
[Spring cache integration](https://docs.spring.io/spring-boot/reference/io/caching.html),
[Ehcache's JCache provider](https://www.ehcache.org/documentation/3.10/107.html),
[copy semantics](https://www.ehcache.org/documentation/3.10/serializers-copiers.html),
and [Spring's JCache factory](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/cache/jcache/JCacheManagerFactoryBean.html).

External Feign clients are registered through a separate framework configuration.
MVC and JPA test slices no longer load provider clients or require provider URLs.
The full-application test retains the real application context, uses an empty
in-memory H2 database and leaves S3/Firebase disabled. It never loads a live
database or an existing record archive.

The existing Spring Data REST starter is retained so repository API exposure is
not silently removed by the build migration. Health status no longer starts a
Firebase record-listener or prints records. An uninitialized Firebase service
returns before reading local database results for a remote write.

## Maintenance access

Public restaurant and violation reads remain anonymous. Maintenance routes,
provider-connectivity details, management endpoints and all HTTP writes require
an administrator. This includes writes exposed by Spring Data REST. Spring
Security supplies authentication, password verification and protection against
cross-site request forgery (CSRF). CSRF protection prevents another site from
using a browser's saved credentials to make a write request.

| Option | Fit | Decision |
| --- | --- | --- |
| Keep unauthenticated maintenance | Any caller can trigger record writes. | Reject. |
| Remove maintenance or the repository API | Removes existing operator and API behavior. | Preserve these features. |
| Spring Security HTTP Basic with an explicitly configured administrator | Uses the matching framework, retains operator calls and requires no new identity provider. | Select for source remediation. No account is enabled by default. |

A clean checkout has an empty user store. It does not create or log a default
password. Configure `MAINTENANCE_ADMIN_USERNAME` and
`MAINTENANCE_ADMIN_PASSWORD_HASH` only through the deployment's private secret
store. The hash must use Spring's `{bcrypt}` format. Do not put a real password
or hash in Git, command arguments, test fixtures or logs. Incomplete settings
stop startup. This change creates no live credential or provider grant.

Before enabling maintenance on a deployed service, require HTTPS, review the
proxy and access boundary, and establish a shared request limit and cost stop.
These deployment controls are not verified by source tests. HTTP Basic is not
safe over plain HTTP. This source change does not deploy or start a service.

Error responses retain the framework's status and protocol headers. Unsupported
methods return 405; invalid inputs return 400. Responses do not serialize an
exception, stack trace, provider message or submitted value. Unexpected-error
logs record only the exception type. Clients must not depend on the former
`throwable` response field. Synthetic tests check each of these paths.

An authorized client first requests `GET /admin/csrf` over HTTPS, retains the
returned session cookie, and supplies the returned token using its named header
on the next maintenance write. Existing PUT and POST routes retain their methods.
Cache clearing changes from GET to `POST /admin/clearCaches`; GET never clears
caches. Cross-origin credentialed maintenance is not enabled. To revoke access,
remove both administrator settings from the private deployment configuration
and apply the service's reviewed restart procedure. Public reads remain available.

Synthetic MVC tests exercise the real security filter chain. Provider operations
are mocked and the complete test process runs without network access. They check
anonymous and non-admin denial, CSRF rejection, authorized maintenance, protected
repository writes and unchanged public reads. They do not prove a deployed
service's authentication, TLS, request limits or credential custody.

Sources checked: [Spring request authorization](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html),
[framework user store](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/in-memory.html),
[password storage](https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html),
[CSRF protection](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html),
and [CSRF tests](https://docs.spring.io/spring-security/reference/servlet/test/mockmvc/csrf.html).

## Validation and recovery

Use the pinned JDK and root wrapper. Both modules have committed, strictly
locked dependency graphs. The normal hosted check resolves those exact versions,
then compiles, tests and packages both modules with kernel networking disabled.
It verifies the actual JDK property as 17.0.21.1+2 before build setup. A passing
folder name or an ambient `java` command is not used as version evidence.

For a dependency change, generate lock candidates with the standard command
`./gradlew --no-daemon --no-scan resolveSecurityDependencies --write-locks` only
on an authorized disposable runner. Review and commit both lockfiles through a
PR, then rerun normal strict resolution and the offline build. The read-only
`security-lock-candidate.yml` PR job prepares the two candidate lockfiles as a
hosted artifact when build declarations change. Review its exact head, artifact
digest and dependency diff before committing candidates. It does not run tests
or make the normal strict validation pass by rewriting its files. Normal CI does
not regenerate locks or rewrite source. Never copy provider credentials into a
test environment. The narrow synthetic SDK-parser key exists only in memory.
Source-test failures remain required failures even when the independent audit
runs afterward to report dependency findings.

The narrow local metadata check found only a placeholder service-account fixture,
with no decodable private key. It was not used for authentication. This check is
not a full secret scan. The file named `Requirements.txt` is a configuration
example, not a Python dependency manifest.

## Historical project notes

[![CircleCI](https://circleci.com/gh/janoulle/NEGARestaurantScores/tree/master.svg?style=svg)](https://circleci.com/gh/janoulle/NEGARestaurantScores/tree/master)
[![SonarQube Quality Gate](https://sonarcloud.io/api/project_badges/measure?project=restaurantscores-project%3Arestaurantscores-server&metric=alert_status)](https://sonarcloud.io/dashboard?id=restaurantscores-project%3Arestaurantscores-server)


# Prerequisites

1. Docker
2. Postman (for easy api querying)

# Docker build instructions
1. Type ```cd restaurantscores-server``` at the root of this project.
2. To build, tag, and push the restaurantscores-server docker image, run ```gradlew buildAndTagImage --console=plain --stacktrace -PdockerImageVersion=YOUR_VERSION -PpathToRepos=/path/to/empty.json```. The `pathToRepos` property should be .json file containing a map of key:value pairs where the value is the remote repository name. You can create an empty json file containing an empty map i.e. `{}` to skip the remote tagging/pushing steps
3. To just build the restaurantscores-server image, run ```gradlew docker --console=plain --stacktrace -PdockerImageVersion=YOUR_VERSION```
4. Note: the --console and --stacktrace flags are for troubleshooting purposes
5. To manually build this image i.e. with the docker commands, this application takes in two build args.
    1. Here's a sample working command: ```gradlew clean bootJar && docker build --build-arg JAR_FILE=build/libs/restaurantscores-server-0.0.1-SNAPSHOT.jar --build-arg PORT=8080 -t restaurantscores-server:YOUR_VERSION -f docker/Dockerfile .```
    2. Be mindful of the path depending on your OS


# Docker run instructions

1. This application relies on environment variables for the app and the database to start.
2. You will need to provide the .env file paths in the docker-compose.yml file or modify the yaml file directly. For an overview of what environment variables are required, review [Requirements.txt](restaurantscores-server/Requirements.txt) as a sample .env file.
3. postgres:latest db environment variable requirements:
    1. POSTGRES_DB=healthinspections
    2. POSTGRES_USER=postgres
    3. POSTGRES_PASSWORD=YOUR_PASSWORD
4. restaurant-scores:latest environment variable requirements:
    1. JDBC_DATABASE_URL -> the url to your postgres db. To use the dockerized postgresql container, update this environment var to look like ```JDBC_DATABASE_URL=jdbc:postgresql://restaurantscores-db:5432/healthinspections```.
    2. JDBC_DATABASE_USERNAME and JDBC_DATABASE_PASSWORD should be db username and password. Note: POSTGRES_PASSWORD needs to match JDBC_DATABASE_PASSWORD.
    3. RELATIVE_PATH_TO_PAGE_STORAGE needs to be a relative path that ends in a slash
    4. APP_DATA_FOLDER needs to be a fully qualified path that does not end in a slash. The two are concatenated in [firebase data](restaurantscores-server/src/main/java/com/janeullah/healthinspectionrecords/domain/PathVariables.java)
5. In the restaurantscores-server/docker/docker-compose.yml file, update the restaurantscores-server.image setting to point to your local or remote image e.g. `restaurantscores-server:YOUR_VERSION`.
6. At the root of the project, open a Terminal tab and type `cd docker`. Then, type `docker-compose up` to start the containers. To gracefully shut down, type ```docker-compose down```

# Health Checks

1. Type `docker ps` at your terminal and you should see the restaurantscores-server app is UP.
2. Alternately, ping `http://localhost:8080/restaurantscores/actuator/health` and you should get a 200 http status code response back and status with a value of 'UP'

# What is this application

1. This is a web service that can perform the following actions
    1. fetches 10 webpages from http://publichealthathens.com/wp/programs/restaurantinspections/
    2. processes the downloaded files and stores the data into the postgresql database. The database model is referenced below: ![alt text](restaurantscores-server/src/main/resources/restaurantscores-erd.png "Entity Relationship diagram for RestaurantScores project")
    3. offers apis to query the processed data (review the exposed endpoints in the *Controller.java classes and select *ControllerTest.java classes
2. Optionally, there are endpoints to push the data in the postgresql datastore to Firebase and Heroku Bonsai. These rely on *your* own Google|Heroku api keys/secrets.
    1. The data is transformed for storage into Firebase. Sample of the generated data: [firebase data](restaurantscores-server/src/main/resources/firebase-schema.json). This data powers a separate project of mine (shameless plug - [NorthEast Georgia Health Inspection Records Android app](http://bit.ly/negarestauranthealthinspections) )
    2. The Heroku push requires the Bonsai addon and the creation of a `restaurants` index. This is used to power searching for the aforementioned Android app.

# Additional Notes

1. The postgresql database is accessible at port 5433 (configured in the docker-compose yaml file). If using pgAdmin to connect to the database, you'll get a series of alarming alerts because the admin pack extension is not installed. You can still browse the database once you get past the alerts.
2. This application runs on post 8080 (see [docker-compose.yml](restaurantscores-server/docker/docker-compose.yml) to change this setting.
3. The context of this application is `/restaurantscores` and the active spring profile is `postgresql`

# In case of problems running the app

1. Please create a github issue with detailed logs and steps to reproduce.