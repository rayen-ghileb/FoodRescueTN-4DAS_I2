-- Runs once, when the PostgreSQL volume is empty.
-- One database and one login per microservice: no service can read the data of another one.
CREATE ROLE foodrescue_matching  LOGIN PASSWORD 'matching_local_dev';
CREATE ROLE surprise_basket      LOGIN PASSWORD 'surprise_local_dev';
CREATE ROLE foodrescue_volunteer LOGIN PASSWORD 'volunteer_local_dev';
CREATE ROLE foodrescue_user      LOGIN PASSWORD 'user_local_dev';
CREATE ROLE foodrescue_impact    LOGIN PASSWORD 'impact_local_dev';

CREATE DATABASE matching_db          OWNER foodrescue_matching;
CREATE DATABASE surprise_basket_db   OWNER surprise_basket;
CREATE DATABASE foodrescue_volunteer OWNER foodrescue_volunteer;
CREATE DATABASE user_db              OWNER foodrescue_user;
CREATE DATABASE impact_db            OWNER foodrescue_impact;

REVOKE CONNECT ON DATABASE matching_db, surprise_basket_db, foodrescue_volunteer, user_db, impact_db FROM PUBLIC;

-- Extensions need the superuser.
\connect matching_db
CREATE EXTENSION IF NOT EXISTS postgis;
\connect foodrescue_volunteer
CREATE EXTENSION IF NOT EXISTS btree_gist;
