\getenv app_password DB_PASSWORD
CREATE ROLE importer LOGIN PASSWORD :'app_password';
GRANT USAGE, CREATE ON SCHEMA public TO importer;
