CREATE TABLE usuario (
  id BIGSERIAL PRIMARY KEY,
  correo VARCHAR(150) UNIQUE NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  rol VARCHAR(20) NOT NULL CHECK (rol IN ('PACIENTE','MEDICO','ADMIN')),
  creado_en TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE paciente (
  id BIGSERIAL PRIMARY KEY,
  usuario_id BIGINT UNIQUE REFERENCES usuario(id),
  nombre VARCHAR(120) NOT NULL,
  fecha_nacimiento DATE NOT NULL,
  sexo VARCHAR(10),
  antecedentes TEXT,
  alergias TEXT,
  medicamentos TEXT,
  es_ficticio BOOLEAN NOT NULL DEFAULT true
);

CREATE TABLE evaluacion (
  id BIGSERIAL PRIMARY KEY,
  paciente_id BIGINT NOT NULL REFERENCES paciente(id),
  estado VARCHAR(20) NOT NULL DEFAULT 'EN_CHAT',
  urgencia VARCHAR(10),
  resultado_ia JSONB,
  alarma_activada BOOLEAN NOT NULL DEFAULT false,
  creado_en TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE mensaje_chat (
  id BIGSERIAL PRIMARY KEY,
  evaluacion_id BIGINT NOT NULL REFERENCES evaluacion(id),
  autor VARCHAR(10) NOT NULL CHECK (autor IN ('PACIENTE','IA')),
  contenido TEXT NOT NULL,
  creado_en TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE revision_medica (
  id BIGSERIAL PRIMARY KEY,
  evaluacion_id BIGINT NOT NULL REFERENCES evaluacion(id),
  medico_id BIGINT NOT NULL REFERENCES usuario(id),
  decision VARCHAR(15) NOT NULL CHECK (decision IN ('CONFIRMA','MODIFICA','DESCARTA')),
  nota TEXT NOT NULL,
  creado_en TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE auditoria (
  id BIGSERIAL PRIMARY KEY,
  usuario_id BIGINT REFERENCES usuario(id),
  accion VARCHAR(40) NOT NULL,
  entidad VARCHAR(40) NOT NULL,
  entidad_id BIGINT,
  creado_en TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_evaluacion_estado_urgencia ON evaluacion(estado, urgencia);