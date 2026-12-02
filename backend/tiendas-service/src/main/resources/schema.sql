CREATE TABLE IF NOT EXISTS tiendas (
    id     BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(40) NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS probadores (
    id              BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tiendaId        BIGINT       NOT NULL,
    numero          INT          NOT NULL,
    ocupado         INT          NOT NULL DEFAULT 0,
    horaInicio      BIGINT       NULL,
    nota            VARCHAR(200) NOT NULL DEFAULT '',
    estadoServicio  VARCHAR(20)  NOT NULL DEFAULT 'ACTIVO',
    motivoServicio  VARCHAR(100) NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS configuracion (
    tiendaId        BIGINT PRIMARY KEY,
    tiempoLimiteMin INT    NOT NULL DEFAULT 15
);

CREATE TABLE IF NOT EXISTS fila (
    tiendaId          BIGINT PRIMARY KEY,
    clientesEsperando INT    NOT NULL DEFAULT 0
);
