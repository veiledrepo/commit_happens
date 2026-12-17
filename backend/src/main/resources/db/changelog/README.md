# Liquibase changelogs: shipment tracker

Copy `src/main/resources/db` into the Spring Boot backend's `src/main/resources/`.

## pom.xml
```xml
<dependency>
  <groupId>org.liquibase</groupId>
  <artifactId>liquibase-core</artifactId>
</dependency>
```

## application.properties
```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/shipment_db
spring.datasource.username=postgres
spring.datasource.password=YOUR_PASSWORD

spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.yaml
# Liquibase owns the schema now, so Hibernate must only check it:
spring.jpa.hibernate.ddl-auto=validate
```

Create the empty database first: `CREATE DATABASE shipment_db;`
Tables are created automatically on the next app start.

## Rules
- Never edit a changeset that has already run. Add a new numbered file (006-...) and include it in the master file.
- Delete `005-seed-sample-data.yaml` from the master include list if you don't want sample rows.
