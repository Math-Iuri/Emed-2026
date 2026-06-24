-- Criar banco de dados
CREATE DATABASE IF NOT EXISTS emeddb
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE emeddb;

-- Tabela pessoa (base)
CREATE TABLE IF NOT EXISTS pessoa (
  id_pessoa BIGINT AUTO_INCREMENT PRIMARY KEY,
  nome VARCHAR(200) NOT NULL,
  telefone VARCHAR(50),
  endereco VARCHAR(300),
  cpf_cnpj VARCHAR(30) UNIQUE,
  ativo TINYINT(1) NOT NULL DEFAULT 1
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Tabela usuario (senha_hash permite NULL)
CREATE TABLE IF NOT EXISTS usuario (
  id_usuario BIGINT AUTO_INCREMENT PRIMARY KEY,
  email VARCHAR(200) NOT NULL UNIQUE,
  senha_hash VARCHAR(255) DEFAULT NULL,
  tipo_usuario VARCHAR(50) NOT NULL,
  id_pessoa BIGINT,
  ativo TINYINT(1) NOT NULL DEFAULT 1,
  CONSTRAINT fk_usuario_pessoa FOREIGN KEY (id_pessoa)
    REFERENCES pessoa(id_pessoa)
    ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Índices adicionais (criação direta)
CREATE INDEX idx_usuario_tipo ON usuario(tipo_usuario);
CREATE INDEX idx_pessoa_cpf ON pessoa(cpf_cnpj);
