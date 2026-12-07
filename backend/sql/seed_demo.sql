-- Datos semilla idempotentes para la demo TT1 de VeciDatoCL.
-- Prerrequisito: los usuarios deben existir previamente en auth.users
-- (creados por backend/scripts/seed_demo.py vía Supabase Auth Admin API o shim local).

-- 1. Catálogo cerrado de 4 oficios
INSERT INTO oficios (codigo, nombre) VALUES
  ('carpinteria', 'Carpintería'),
  ('gasfiteria',  'Gasfitería sanitaria'),
  ('pintura',     'Pintura'),
  ('cerrajeria',  'Cerrajería')
ON CONFLICT (codigo) DO NOTHING;

-- 2. 12 sectores representativos de Puente Alto
INSERT INTO sectores (nombre, comuna) VALUES
  ('Plaza de Puente Alto',  'Puente Alto'),
  ('Las Vizcachas',         'Puente Alto'),
  ('Bajos de Mena',         'Puente Alto'),
  ('Ciudad del Este',       'Puente Alto'),
  ('El Peñón',              'Puente Alto'),
  ('Sótero del Río',        'Puente Alto'),
  ('Casas Viejas',          'Puente Alto'),
  ('Gabriela',              'Puente Alto'),
  ('San Carlos',            'Puente Alto'),
  ('Parque San Francisco',  'Puente Alto'),
  ('Nocedal',               'Puente Alto'),
  ('Los Toros',             'Puente Alto')
ON CONFLICT (nombre) DO NOTHING;

-- 3. Perfiles vinculados dinámicamente a auth.users por email
INSERT INTO perfiles (id, rol, nombre_visible, telefono_e164)
SELECT u.id, v.rol::rol_cuenta, v.nombre_visible, v.telefono_e164
FROM (
  VALUES
    ('cliente.a@demo.vecidato.cl',             'cliente',   'Ana Cliente',      '+56911111111'),
    ('prestador.b@demo.vecidato.cl',           'prestador', 'Bruno Gasfiter',   '+56922222222'),
    ('tercero.c@demo.vecidato.cl',             'cliente',   'Carlos Tercero',   '+56933333333'),
    ('admin@demo.vecidato.cl',                 'admin',     'Admin VeciDato',   NULL),
    ('prestador.carpinteria@demo.vecidato.cl', 'prestador', 'Diego Carpintero', '+56944444444'),
    ('prestador.pintura@demo.vecidato.cl',     'prestador', 'Elena Pintora',    '+56955555555')
) AS v(email, rol, nombre_visible, telefono_e164)
JOIN auth.users u ON lower(u.email) = lower(v.email)
ON CONFLICT (id) DO NOTHING;

-- 4. Fichas públicas de prestadores (Prestador B + 2 adicionales para filtros en demo)
INSERT INTO prestadores (perfil_id, descripcion, publicado)
SELECT u.id, v.descripcion, v.publicado
FROM (
  VALUES
    ('prestador.b@demo.vecidato.cl',           'Gasfiter sanitario y cerrajero con experiencia en Puente Alto.', true),
    ('prestador.carpinteria@demo.vecidato.cl', 'Fabricación y reparación de muebles y puertas de madera.',       true),
    ('prestador.pintura@demo.vecidato.cl',     'Pintura interior, exterior y preparación superficial.',          true)
) AS v(email, descripcion, publicado)
JOIN auth.users u ON lower(u.email) = lower(v.email)
ON CONFLICT (perfil_id) DO NOTHING;

-- 5. Oficios declarados por cada prestador
INSERT INTO prestador_oficios (prestador_id, oficio_id)
SELECT u.id, o.id
FROM (
  VALUES
    ('prestador.b@demo.vecidato.cl',           'gasfiteria'),
    ('prestador.b@demo.vecidato.cl',           'cerrajeria'),
    ('prestador.carpinteria@demo.vecidato.cl', 'carpinteria'),
    ('prestador.pintura@demo.vecidato.cl',     'pintura')
) AS v(email, codigo)
JOIN auth.users u ON lower(u.email) = lower(v.email)
JOIN oficios o ON o.codigo = v.codigo
ON CONFLICT (prestador_id, oficio_id) DO NOTHING;

-- 6. Sectores de cobertura en Puente Alto
INSERT INTO coberturas (prestador_id, sector_id)
SELECT u.id, s.id
FROM (
  VALUES
    ('prestador.b@demo.vecidato.cl',           'Plaza de Puente Alto'),
    ('prestador.b@demo.vecidato.cl',           'Las Vizcachas'),
    ('prestador.b@demo.vecidato.cl',           'Sótero del Río'),
    ('prestador.carpinteria@demo.vecidato.cl', 'Ciudad del Este'),
    ('prestador.carpinteria@demo.vecidato.cl', 'El Peñón'),
    ('prestador.carpinteria@demo.vecidato.cl', 'Las Vizcachas'),
    ('prestador.pintura@demo.vecidato.cl',     'Plaza de Puente Alto'),
    ('prestador.pintura@demo.vecidato.cl',     'Bajos de Mena'),
    ('prestador.pintura@demo.vecidato.cl',     'Gabriela')
) AS v(email, sector_nombre)
JOIN auth.users u ON lower(u.email) = lower(v.email)
JOIN sectores s ON s.nombre = v.sector_nombre
ON CONFLICT (prestador_id, sector_id) DO NOTHING;
