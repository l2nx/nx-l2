-- One role and one schema per server, as an operator sets them up; the servers create their tables themselves.
\getenv password SPRING_DATASOURCE_PASSWORD

CREATE ROLE l2nx_login LOGIN PASSWORD :'password';
CREATE SCHEMA login AUTHORIZATION l2nx_login;

CREATE ROLE l2nx_game LOGIN PASSWORD :'password';
CREATE SCHEMA game AUTHORIZATION l2nx_game;
