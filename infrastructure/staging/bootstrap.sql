\set ON_ERROR_STOP on
\getenv db POSTGRES_DB
\getenv migrator_password FLYWAY_PASSWORD
\getenv runtime_password LAK_RUNTIME_PASSWORD

CREATE ROLE lak_flyway LOGIN PASSWORD :'migrator_password';
CREATE ROLE lak_runtime LOGIN PASSWORD :'runtime_password';
ALTER DATABASE :"db" OWNER TO lak_flyway;
REVOKE ALL ON DATABASE :"db" FROM PUBLIC;
GRANT CONNECT ON DATABASE :"db" TO lak_runtime;
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO lak_runtime;
