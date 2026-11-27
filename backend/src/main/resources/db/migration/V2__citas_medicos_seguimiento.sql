-- V2: médicos, citas, seguimiento clínico y bitácora detallada

ALTER TABLE usuario ADD COLUMN nombre VARCHAR(120);
ALTER TABLE usuario ADD COLUMN activo BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE usuario ADD COLUMN ultimo_acceso TIMESTAMPTZ;

ALTER TABLE paciente ADD COLUMN telefono VARCHAR(20);
ALTER TABLE paciente ADD COLUMN tipo_sangre VARCHAR(5);
ALTER TABLE paciente ADD COLUMN contacto_emergencia VARCHAR(160);

CREATE TABLE medico (
  id BIGSERIAL PRIMARY KEY,
  usuario_id BIGINT UNIQUE NOT NULL REFERENCES usuario(id),
  nombre VARCHAR(120) NOT NULL,
  especialidad VARCHAR(80) NOT NULL,
  cedula_profesional VARCHAR(20) UNIQUE NOT NULL,
  telefono VARCHAR(20),
  consultorio VARCHAR(60),
  creado_en TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE evaluacion ADD COLUMN motivo VARCHAR(250);
ALTER TABLE evaluacion ADD COLUMN medico_id BIGINT REFERENCES medico(id);
ALTER TABLE evaluacion ADD COLUMN finalizado_en TIMESTAMPTZ;
ALTER TABLE evaluacion ADD CONSTRAINT chk_evaluacion_estado
  CHECK (estado IN ('EN_CHAT','PENDIENTE_REVISION','REVISADA','CERRADA'));
ALTER TABLE evaluacion ADD CONSTRAINT chk_evaluacion_urgencia
  CHECK (urgencia IS NULL OR urgencia IN ('BAJA','MEDIA','ALTA','URGENTE'));
CREATE INDEX idx_evaluacion_paciente ON evaluacion(paciente_id, creado_en DESC);

CREATE INDEX idx_mensaje_chat_evaluacion ON mensaje_chat(evaluacion_id, creado_en);

CREATE TABLE cita (
  id BIGSERIAL PRIMARY KEY,
  paciente_id BIGINT NOT NULL REFERENCES paciente(id),
  medico_id BIGINT NOT NULL REFERENCES medico(id),
  evaluacion_id BIGINT REFERENCES evaluacion(id),
  fecha_hora TIMESTAMPTZ NOT NULL,
  duracion_min INT NOT NULL DEFAULT 30,
  motivo VARCHAR(250),
  estado VARCHAR(15) NOT NULL DEFAULT 'PROGRAMADA'
    CHECK (estado IN ('PROGRAMADA','EN_CURSO','ATENDIDA','CANCELADA','NO_ASISTIO')),
  notas TEXT,
  creado_en TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_cita_medico_fecha ON cita(medico_id, fecha_hora);
CREATE INDEX idx_cita_paciente_fecha ON cita(paciente_id, fecha_hora);

CREATE TABLE seguimiento (
  id BIGSERIAL PRIMARY KEY,
  paciente_id BIGINT NOT NULL REFERENCES paciente(id),
  medico_id BIGINT NOT NULL REFERENCES medico(id),
  evaluacion_id BIGINT REFERENCES evaluacion(id),
  nota TEXT NOT NULL,
  indicaciones TEXT,
  estado_paciente VARCHAR(15) CHECK (estado_paciente IN ('MEJORA','ESTABLE','EMPEORA')),
  proxima_revision DATE,
  creado_en TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_seguimiento_paciente ON seguimiento(paciente_id, creado_en DESC);

ALTER TABLE auditoria ADD COLUMN detalle VARCHAR(300);
CREATE INDEX idx_auditoria_usuario_fecha ON auditoria(usuario_id, creado_en DESC);
