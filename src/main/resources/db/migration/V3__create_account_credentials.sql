CREATE TABLE account_credentials (
    id BIGINT NOT NULL AUTO_INCREMENT,
    account_id BIGINT NOT NULL,
    username VARCHAR(40) NOT NULL,
    password VARCHAR(60) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_credentials_account UNIQUE (account_id),
    CONSTRAINT uk_credentials_username UNIQUE (username),
    CONSTRAINT fk_credentials_account FOREIGN KEY (account_id) REFERENCES accounts (id)
) ENGINE=InnoDB;

-- Senha inicial das três contas: senha123. O hash é BCrypt.
INSERT INTO account_credentials (account_id, username, password, created_at) VALUES
    (1, 'ana', '$2a$10$BFO2z.jb8MbHzj2IpLDnFuI1dgani9FKLpNAfLrVw12C6STw26prS', CURRENT_TIMESTAMP(6)),
    (2, 'bruno', '$2a$10$BFO2z.jb8MbHzj2IpLDnFuI1dgani9FKLpNAfLrVw12C6STw26prS', CURRENT_TIMESTAMP(6)),
    (3, 'carla', '$2a$10$BFO2z.jb8MbHzj2IpLDnFuI1dgani9FKLpNAfLrVw12C6STw26prS', CURRENT_TIMESTAMP(6));
