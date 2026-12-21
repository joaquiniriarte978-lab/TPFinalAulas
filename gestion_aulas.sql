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
    equipamiento VARCHAR(255),
    codigo_plano VARCHAR(40) UNIQUE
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
    -- Las tutorías se reservan sin comisión y con profesor y materia propios.
    id_profesor_tutoria INT,
    id_materia_tutoria  INT,
    id_aula       INT,
    fecha         DATE,
    hora_inicio   TIME,
    hora_fin      TIME,
    estado_reserva VARCHAR(15),  -- 'RESERVADA' | 'FINALIZADA'
    CONSTRAINT fk_reserva_profesor_tutoria FOREIGN KEY (id_profesor_tutoria) REFERENCES profesor(id),
    CONSTRAINT fk_reserva_materia_tutoria  FOREIGN KEY (id_materia_tutoria) REFERENCES materia(id),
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

INSERT IGNORE INTO aula (nombre, capacidad, tipo, equipamiento, codigo_plano) VALUES
    ('Taller Garage',      35,  'LABORATORIO',         '93.7 m² · Taller mecánico y prácticas',       'PB-TALLER-GARAGE'),
    ('Taller 1 Soldadura', 35,  'LABORATORIO',         '94.5 m² · Equipos de soldadura y bancos',     'PB-TALLER-1'),
    ('Lab. Acuicultura',   45,  'LABORATORIO',         '157.5 m² · Estanques y equipamiento',         'PB-ACUICULTURA'),
    ('Lab. Procesos',      30,  'LABORATORIO',         '53.8 m² · Mesadas de ensayo',                 'PB-LAB-GENERAL'),
    ('Lab. Química',       25,  'LABORATORIO',         '34.3 m² · Campana y mesadas químicas',        'PB-LAB-QUIMICA'),
    ('Lab. Microbiología', 25,  'LABORATORIO',         '31.8 m² · Sector de siembra y cultivo',       'PB-LAB-MICRO'),
    ('Análisis Sensorial', 24,  'LABORATORIO',         '30.5 m² · Cabinas de cata y ensayo',          'PB-LAB-SENSORIAL'),
    ('Aula 01',            36,  'AULA',                '36.4 m² · Pizarrón y proyector',              'PB-AULA-01'),
    ('Aula 02',            35,  'AULA',                '35.3 m² · Pizarrón y proyector',              'PB-AULA-02'),
    ('Aula 03',            32,  'AULA',                '32.0 m² · Pizarrón y proyector',              'PB-AULA-03'),
    ('Aula 04',            28,  'AULA',                '28.5 m² · Pizarrón',                          'PB-AULA-04'),
    ('Aula 05',            34,  'AULA',                '34.2 m² · Pizarrón y proyector',              'PB-AULA-05'),
    ('Aula 06',            34,  'AULA',                '33.5 m² · Pizarrón y proyector',              'PB-AULA-06'),
    ('Aula 07',            30,  'AULA',                '30.0 m² · Pizarrón y proyector',              'PB-AULA-07'),
    ('Sala Idiomas 1',     30,  'LABORATORIO_IDIOMAS', '32.9 m² · Audio y pantalla',                  'PB-IDIOMAS-SALA-1'),
    ('Lab. Idiomas 1',     30,  'LABORATORIO_IDIOMAS', '30.3 m² · Cabinas de audio y proyector',      'PB-IDIOMAS-1'),
    ('Lab. Idiomas 2',     24,  'LABORATORIO_IDIOMAS', '23.0 m² · Audio y proyector',                 'PB-IDIOMAS-2'),
    ('Lab. Computación 2', 45,  'LABORATORIO',         '85.8 m² · PCs en red y proyector',            'PB-COMP-2'),
    ('Lab. Computación 3', 28,  'LABORATORIO',         '29.7 m² · PCs en red y proyector',            'PB-COMP-3'),
    ('Lab. Computación 4', 35,  'LABORATORIO',         '44.7 m² · PCs en red y proyector',            'PB-COMP-4'),
    ('Lab. Computación 5', 38,  'LABORATORIO',         '50.0 m² · PCs en red y proyector',            'PB-COMP-5'),
    ('Lab. Comp. 6 y 7',   50,  'LABORATORIO',         '88.7 m² · Sala doble de PCs y proyector',     'PB-COMP-6-7'),
    ('Lab. Computación 8', 32,  'LABORATORIO',         '36.5 m² · PCs en red y proyector',            'PB-COMP-8'),
    ('Lab. Mecánico',      30,  'LABORATORIO',         'Ensayos mecánicos y banco de pruebas',        'PB-LAB-MECANICO'),
    ('Aula 3 Oeste',       35,  'AULA',                'Ala oeste · Pizarrón y ventilación natural',  'PA-AULA-3'),
    ('Aula 2 Oeste',       35,  'AULA',                'Ala oeste · Pizarrón y ventilación natural',  'PA-AULA-2'),
    ('Aula 1 Oeste',       35,  'AULA',                'Ala oeste · Pizarrón y ventilación natural',  'PA-AULA-1'),
    ('Taller 2',           40,  'LABORATORIO',         '94.5 m² · Talleres comunitarios',             'PA-TALLER-2'),
    ('Aula Sur 1',         45,  'AULA',                '65.0 m² · Bloque sur · Pizarrón',             'PA-AULA-SUR-1'),
    ('Aula Sur 2',         45,  'AULA',                '65.0 m² · Bloque sur · Pizarrón',             'PA-AULA-SUR-2'),
    ('Aula 102',           42,  'AULA',                '48.7 m² · Pizarrón y proyector',              'PA-AULA-102'),
    ('Aula 103',           55,  'AULA',                '63.8 m² · Pizarrón y proyector',              'PA-AULA-103'),
    ('Aula 104',           26,  'AULA',                '26.7 m² · Pizarrón',                          'PA-AULA-104'),
    ('Aula 105',           26,  'AULA',                '26.0 m² · Pizarrón',                          'PA-AULA-105'),
    ('Aula 106',           30,  'AULA',                '31.1 m² · Pizarrón y proyector',              'PA-AULA-106'),
    ('Aula 107',           27,  'AULA',                '27.1 m² · Pizarrón',                          'PA-AULA-107'),
    ('Aula 108',           48,  'AULA',                '52.3 m² · Pizarrón y proyector',              'PA-AULA-108'),
    ('Aula 110',           36,  'AULA',                '36.4 m² · Pizarrón y proyector',              'PA-AULA-110'),
    ('Aula 111',           35,  'AULA',                '35.3 m² · Pizarrón y proyector',              'PA-AULA-111'),
    ('Aula 112',           32,  'AULA',                '32.0 m² · Pizarrón y proyector',              'PA-AULA-112'),
    ('Aula 113',           28,  'AULA',                '28.5 m² · Pizarrón',                          'PA-AULA-113'),
    ('Aula 114',           34,  'AULA',                '34.2 m² · Pizarrón y proyector',              'PA-AULA-114'),
    ('Aula 115',           34,  'AULA',                '33.5 m² · Pizarrón y proyector',              'PA-AULA-115'),
    ('Aula 116',           28,  'AULA',                '28.8 m² · Pizarrón',                          'PA-AULA-116'),
    ('Aula 117',           55,  'AULA',                '61.2 m² · Pizarrón y proyector',              'PA-AULA-117'),
    ('Aula 118',           38,  'AULA',                '40.4 m² · Pizarrón y proyector',              'PA-AULA-118'),
    ('Aula 119',           40,  'AULA',                '41.7 m² · Pizarrón y proyector',              'PA-AULA-119'),
    ('Lab. Cs. Básicas',   38,  'LABORATORIO',         '41.8 m² · Física y química general',          'PA-LAB-BASICAS'),
    ('Lab. Microb. PA',    32,  'LABORATORIO',         '37.1 m² · Siembra y microscopía',             'PA-LAB-MICRO'),
    ('Aula Magna',         100, 'SUM',                 '168.6 m² · Auditorio, sonido y proyector',    'PA-AULA-MAGNA');

-- HU-31: mapa de mesas de cada aula, armado según su capacidad (una mesa por lugar).
--   * Grilla un poco más ancha que profunda:
--       columnas = CEIL(RAIZ(capacidad * 1.3)), con un máximo de 15
--       filas    = las necesarias para llegar a la capacidad
--     Ejemplos: 24 -> 6 col x 4 filas | 36 -> 7 x 6 (la última incompleta) | 100 -> 12 x 9
--   * Se llena desde el frente y de izquierda a derecha, igual que numera el backend.
--   * Llevan computadora solo los LABORATORIO cuyo equipamiento menciona PCs.
--   * Solo se cargan las aulas que todavía no tienen mesas (no duplica si se corre otra vez).
INSERT INTO mesa (id_aula, fila, columna, numero, tiene_computadora)
WITH RECURSIVE
    lugar (i) AS (
        SELECT 0
        UNION ALL
        SELECT i + 1 FROM lugar WHERE i < 99          -- capacidad máxima de un aula: 100
    ),
    aula_sin_mesas AS (
        SELECT a.id,
               a.capacidad,
               LEAST(15, GREATEST(1, CEIL(SQRT(a.capacidad * 1.3)))) AS columnas,
               COALESCE(a.tipo = 'LABORATORIO' AND a.equipamiento LIKE '%PC%', 0) AS con_pc
        FROM aula a
        WHERE NOT EXISTS (SELECT 1 FROM mesa m WHERE m.id_aula = a.id)
    )
SELECT s.id,
       FLOOR(l.i / s.columnas),
       MOD(l.i, s.columnas),
       l.i + 1,
       s.con_pc
FROM aula_sin_mesas s
JOIN lugar l ON l.i < s.capacidad
ORDER BY s.id, l.i;
