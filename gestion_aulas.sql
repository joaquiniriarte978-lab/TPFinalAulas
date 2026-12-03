CREATE DATABASE IF NOT EXISTS gestion_aulas
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE gestion_aulas;

CREATE TABLE IF NOT EXISTS usuario (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    nombre      VARCHAR(100) NOT NULL,
    email       VARCHAR(255) NOT NULL UNIQUE,
    contrasenia VARCHAR(255) NOT NULL,
    rol         ENUM('PROFESOR', 'ALUMNO', 'ADMIN') NOT NULL
);

CREATE TABLE IF NOT EXISTS aula (
    id           INT         AUTO_INCREMENT PRIMARY KEY,
    nombre       VARCHAR(20) NOT NULL UNIQUE,
    capacidad    INT         NOT NULL,
    tipo         VARCHAR(30),
    equipamiento VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS materia (
    id                   INT         AUTO_INCREMENT PRIMARY KEY,
    nombre               VARCHAR(20) NOT NULL UNIQUE,
    requiere_laboratorio BIT         NOT NULL DEFAULT 0,
    tomos_semanales      INT         NOT NULL DEFAULT 1
);

CREATE TABLE IF NOT EXISTS profesor (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    usuario_id INT UNIQUE,
    CONSTRAINT fk_profesor_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS profesor_materias (
    profesor_id INT NOT NULL,
    materias_id INT NOT NULL,
    PRIMARY KEY (profesor_id, materias_id),
    CONSTRAINT fk_pm_profesor FOREIGN KEY (profesor_id) REFERENCES profesor(id) ON DELETE CASCADE,
    CONSTRAINT fk_pm_materia  FOREIGN KEY (materias_id) REFERENCES materia(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS comision (
    id_comision  INT AUTO_INCREMENT PRIMARY KEY,
    id_profesor  INT,
    id_materia   INT,
    cant_alumnos INT         NOT NULL,
    horario      VARCHAR(10) NOT NULL,  -- 'MAÑANA' | 'TARDE' | 'NOCHE'
    fecha_inicio DATE        NOT NULL,
    fecha_fin    DATE        NOT NULL,
    CONSTRAINT fk_comision_profesor FOREIGN KEY (id_profesor) REFERENCES profesor(id) ON DELETE CASCADE,
    CONSTRAINT fk_comision_materia  FOREIGN KEY (id_materia)  REFERENCES materia(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS clase_fija (
    id             INT         AUTO_INCREMENT PRIMARY KEY,
    id_comision    INT         NOT NULL,
    id_aula        INT,
    dia_semana     VARCHAR(15),  -- 'LUNES' | 'MARTES' | 'MIERCOLES' | 'JUEVES' | 'VIERNES' | 'SABADO'
    bloque_horario VARCHAR(15) NOT NULL,  -- 'BLOQUE_1' | 'BLOQUE_2' | 'BLOQUE_3' | 'BLOQUE_4' | 'BLOQUE_5' | 'BLOQUE_6'
    CONSTRAINT uk_clase_comision_dia_bloque UNIQUE (id_comision, dia_semana, bloque_horario),
    CONSTRAINT fk_cf_comision FOREIGN KEY (id_comision) REFERENCES comision(id_comision) ON DELETE CASCADE,
    CONSTRAINT fk_cf_aula     FOREIGN KEY (id_aula)     REFERENCES aula(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS reserva (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    comision      INT,
    id_aula       INT,
    fecha         DATE,
    hora_inicio   TIME,
    hora_fin      TIME,
    estado_reserva VARCHAR(15),  -- 'RESERVADA' | 'FINALIZADA'
    CONSTRAINT fk_reserva_comision FOREIGN KEY (comision) REFERENCES comision(id_comision) ON DELETE CASCADE,
    CONSTRAINT fk_reserva_aula     FOREIGN KEY (id_aula)  REFERENCES aula(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS clase_fija_liberada (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    id_clase_fija   INT NOT NULL,
    fecha          DATE NOT NULL,
    id_reserva     INT UNIQUE,
    CONSTRAINT uk_liberacion_fecha UNIQUE (id_clase_fija, fecha),
    CONSTRAINT fk_cfl_clase_fija FOREIGN KEY (id_clase_fija) REFERENCES clase_fija(id) ON DELETE CASCADE,
    CONSTRAINT fk_cfl_reserva FOREIGN KEY (id_reserva) REFERENCES reserva(id)
);

-- HU-31: distribución de mesas por aula (mapa en forma de grilla)
-- Cada mesa ocupa una celda (fila, columna) del aula. La fila 0 es la del frente.
-- Se crea antes que "aviso" porque un aviso puede apuntar a una mesa.
CREATE TABLE IF NOT EXISTS mesa (
    id                INT AUTO_INCREMENT PRIMARY KEY,
    id_aula           INT NOT NULL,
    fila              INT NOT NULL,
    columna           INT NOT NULL,
    numero            INT NOT NULL,            -- número visible (1, 2, 3...) en orden de lectura
    tiene_computadora BIT NOT NULL DEFAULT 0,  -- solo puede valer 1 en aulas de tipo LABORATORIO
    CONSTRAINT uk_mesa_posicion UNIQUE (id_aula, fila, columna),
    CONSTRAINT fk_mesa_aula FOREIGN KEY (id_aula) REFERENCES aula(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS aviso (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    id_aula     INT,
    id_usuario  INT,
    mensaje     VARCHAR(255),
    estado      VARCHAR(15),  -- 'PENDIENTE' | 'RESUELTO' | 'EN_REVISION'
    fecha       DATE,
    fecha_actualizacion DATE,
    -- HU-31: mesa afectada (NULL = problema general del aula) y qué parte de ella falla
    id_mesa           INT,
    elemento_afectado VARCHAR(15),  -- 'MESA' | 'COMPUTADORA' (NULL si no hay mesa)
    CONSTRAINT fk_aviso_aula   FOREIGN KEY (id_aula)    REFERENCES aula(id) ON DELETE CASCADE,
    CONSTRAINT fk_aviso_usuario FOREIGN KEY (id_usuario) REFERENCES usuario(id) ON DELETE CASCADE,
    CONSTRAINT fk_aviso_mesa   FOREIGN KEY (id_mesa)    REFERENCES mesa(id)
);

CREATE TABLE IF NOT EXISTS clase_favorita (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    id_usuario  INT NOT NULL,
    id_comision INT NOT NULL,
    CONSTRAINT uk_favorita_usuario_comision UNIQUE (id_usuario, id_comision),
    CONSTRAINT fk_favorita_usuario  FOREIGN KEY (id_usuario)  REFERENCES usuario(id)          ON DELETE CASCADE,
    CONSTRAINT fk_favorita_comision FOREIGN KEY (id_comision) REFERENCES comision(id_comision) ON DELETE CASCADE
);
