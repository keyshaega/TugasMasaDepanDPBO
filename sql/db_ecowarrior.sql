-- Database Eco Warrior (sesuai modul: satu tabel, empat kolom)
CREATE DATABASE db_ecowarrior;

USE db_ecowarrior;

CREATE TABLE tachievement (
    username VARCHAR(50) PRIMARY KEY,
    destroyer INT DEFAULT 0,
    fire INT DEFAULT 0,
    achievement INT DEFAULT 0
);
