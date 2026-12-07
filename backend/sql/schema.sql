-- VeciDatoCL · Esquema físico propuesto · Paquete B · versión 1.1 · 04-11-2026
-- PostgreSQL 15+ en Supabase. Diseño validado con prueba_humo (ver prueba_humo_resultado.txt);
-- no constituye backend desplegado.
--
-- Principio: la app Android solo llama a la API FastAPI. La API usa service_role y ejecuta las
-- funciones de transición. Usuarios anon/authenticated: sin EXECUTE sobre funciones, sin políticas
-- de escritura y lectura pública solo mediante vistas con columnas limitadas.
--
-- Cambios respecto de 1.0 (03-11-2026):
--  * Se revoca EXECUTE de las funciones SECURITY DEFINER a PUBLIC/anon/authenticated (antes un
--    usuario podía invocarlas por RPC suplantando p_actor) y se fija search_path.
--  * Lectura pública por vistas (v_prestadores_publicos, v_trabajos_publicos,
--    v_valoraciones_publicas, v_resumen_prestador); las tablas base solo las leen las partes.
--  * revisar(): rechaza confirmar dos veces la misma versión.
--  * valorar(): valida 1–5 y devuelve VALIDACION antes de la restricción CHECK.
--  * Nueva función resolver_retiro().
--  * CHECK observacion_con_texto: en 1.0 aceptaba texto NULL (char_length(NULL) es NULL y el CHECK
--    no falla con NULL). Detectado por la prueba de humo automatizada.

create extension if not exists pgcrypto;

-- ---------- Tipos enumerados ----------
create type rol_cuenta       as enum ('cliente','prestador','admin');
create type estado_cuenta    as enum ('activo','suspendido','retirado');
create type estado_servicio  as enum ('solicitado','aceptado','rechazado','cancelado');
create type estado_evidencia as enum ('sin_evidencia','registrado','confirmado','observado','con_replica');
create type momento_foto     as enum ('antes','despues');
create type tipo_revision    as enum ('confirmacion','observacion');
create type objeto_retirable as enum ('perfil','servicio','archivo','valoracion','revision');
create type motivo_retiro    as enum ('privacidad','contenido_ilicito','baja_cuenta','otro');
create type estado_retiro    as enum ('pendiente','aceptada','rechazada');
create type categoria_texto  as enum ('carpinteria','gasfiteria','pintura','cerrajeria','ambigua_insuficiente','fuera_catalogo');

-- ---------- Cuentas y catálogo ----------
create table perfiles (
  id             uuid primary key references auth.users(id) on delete cascade,
  rol            rol_cuenta    not null default 'cliente',
  nombre_visible varchar(60)   not null check (char_length(nombre_visible) between 2 and 60),
  telefono_e164  varchar(16)   check (telefono_e164 ~ '^\+569[0-9]{8}$'),
  estado         estado_cuenta not null default 'activo',
  creado_en      timestamptz   not null default now(),
  actualizado_en timestamptz   not null default now()
);
create table prestadores (
  perfil_id   uuid primary key references perfiles(id) on delete cascade,
  descripcion varchar(400),
  publicado   boolean not null default false,
  retirado_en timestamptz
);
create table oficios (
  id     smallint generated always as identity primary key,
  codigo varchar(20) not null unique check (codigo in ('carpinteria','gasfiteria','pintura','cerrajeria')),
  nombre varchar(40) not null
);
create table prestador_oficios (
  prestador_id uuid     references prestadores(perfil_id) on delete cascade,
  oficio_id    smallint references oficios(id),
  primary key (prestador_id, oficio_id)
);
create table sectores (
  id     smallint generated always as identity primary key,
  nombre varchar(60) not null unique,
  comuna varchar(40) not null default 'Puente Alto'
);
create table coberturas (
  prestador_id uuid     references prestadores(perfil_id) on delete cascade,
  sector_id    smallint references sectores(id),
  primary key (prestador_id, sector_id)
);

-- ---------- Servicios y evidencia ----------
create table servicios (
  id               uuid primary key default gen_random_uuid(),
  cliente_id       uuid not null references perfiles(id),
  prestador_id     uuid not null references prestadores(perfil_id),
  oficio_id        smallint not null,
  sector_id        smallint not null references sectores(id),
  descripcion      varchar(500) not null check (char_length(descripcion) between 3 and 500),
  estado_servicio  estado_servicio  not null default 'solicitado',
  estado_evidencia estado_evidencia not null default 'sin_evidencia',
  version_vigente  smallint check (version_vigente >= 1),
  publicado        boolean not null default true,
  creado_en        timestamptz not null default now(),
  aceptado_en      timestamptz,
  constraint partes_distintas check (cliente_id <> prestador_id),
  constraint oficio_del_prestador foreign key (prestador_id, oficio_id)
    references prestador_oficios(prestador_id, oficio_id),
  constraint evidencia_requiere_aceptacion check
    (estado_evidencia = 'sin_evidencia' or estado_servicio = 'aceptado')
);
create index on servicios (prestador_id, estado_evidencia);
create index on servicios (cliente_id);

create table versiones_evidencia (
  id                uuid primary key default gen_random_uuid(),
  servicio_id       uuid not null references servicios(id) on delete cascade,
  numero            smallint not null check (numero >= 1),
  creada_por        uuid not null references perfiles(id),
  creada_en         timestamptz not null default now(),
  manifiesto_sha256 char(64) not null check (manifiesto_sha256 ~ '^[0-9a-f]{64}$'),
  unique (servicio_id, numero)
);
create table archivos (
  id           uuid primary key default gen_random_uuid(),
  version_id   uuid not null references versiones_evidencia(id) on delete cascade,
  momento      momento_foto not null,
  orden        smallint not null check (orden between 1 and 3),
  ruta_storage text not null unique,
  mime         varchar(20) not null check (mime = 'image/jpeg'),
  bytes        integer not null check (bytes between 1 and 2097152),
  ancho_px     smallint not null check (ancho_px between 1 and 2048),
  alto_px      smallint not null check (alto_px between 1 and 2048),
  sha256       char(64) not null check (sha256 ~ '^[0-9a-f]{64}$'),
  eliminado_en timestamptz,
  unique (version_id, momento, orden)
);
create table revisiones (
  id          uuid primary key default gen_random_uuid(),
  servicio_id uuid not null references servicios(id) on delete cascade,
  version_id  uuid not null references versiones_evidencia(id),
  autor_id    uuid not null references perfiles(id),
  tipo        tipo_revision not null,
  texto       varchar(1000),
  creada_en   timestamptz not null default now(),
  constraint observacion_con_texto check (tipo = 'confirmacion' or (texto is not null and char_length(btrim(texto)) >= 1))
);
create table replicas (
  id          uuid primary key default gen_random_uuid(),
  revision_id uuid not null unique references revisiones(id) on delete cascade,
  autor_id    uuid not null references perfiles(id),
  texto       varchar(1000) not null check (char_length(texto) >= 1),
  creada_en   timestamptz not null default now()
);
create table valoraciones (
  id          uuid primary key default gen_random_uuid(),
  servicio_id uuid not null unique references servicios(id) on delete cascade,
  cliente_id  uuid not null references perfiles(id),
  version_id  uuid not null references versiones_evidencia(id),
  estrellas   smallint not null check (estrellas between 1 and 5),
  comentario  varchar(500),
  publicado   boolean not null default true,
  creada_en   timestamptz not null default now()
);

-- ---------- Bitácora, retiro y clasificación ----------
create table eventos (
  id          bigint generated always as identity primary key,
  servicio_id uuid references servicios(id) on delete set null,
  actor_id    uuid references perfiles(id) on delete set null,
  tipo        varchar(40) not null,
  objeto_tipo varchar(30) not null,
  objeto_id   text not null,
  datos       jsonb,
  creado_en   timestamptz not null default now()
);
create table solicitudes_retiro (
  id                uuid primary key default gen_random_uuid(),
  solicitante_id    uuid not null references perfiles(id),
  objeto_tipo       objeto_retirable not null,
  objeto_id         uuid not null,
  motivo            motivo_retiro not null,
  detalle           varchar(500),
  estado            estado_retiro not null default 'pendiente',
  resuelta_por      uuid references perfiles(id),
  resolucion        varchar(500),
  creada_en         timestamptz not null default now(),
  resuelta_en       timestamptz,
  eliminar_antes_de timestamptz,
  constraint resolucion_completa check
    (estado = 'pendiente' or (resuelta_por is not null and resuelta_en is not null and resolucion is not null)),
  constraint plazo_30_dias check
    (estado <> 'aceptada' or eliminar_antes_de = resuelta_en + interval '30 days')
);
create table clasificaciones (
  id                 bigint generated always as identity primary key,
  perfil_id          uuid references perfiles(id) on delete set null,
  categoria_sugerida categoria_texto not null,
  categoria_elegida  categoria_texto,
  precaucion         boolean not null default false,
  modelo             varchar(60) not null,
  latencia_ms        integer not null check (latencia_ms >= 0),
  creada_en          timestamptz not null default now()
);

-- ---------- Inmutabilidad ----------
create function fn_inmutable_partes() returns trigger language plpgsql as $$
begin
  if new.cliente_id <> old.cliente_id or new.prestador_id <> old.prestador_id or new.creado_en <> old.creado_en then
    raise exception 'PARTES_INMUTABLES' using errcode = '23514';
  end if;
  return new;
end $$;
create trigger tg_servicios_partes before update on servicios for each row execute function fn_inmutable_partes();

create function fn_solo_insercion() returns trigger language plpgsql as $$
begin raise exception 'SOLO_INSERCION %', tg_table_name using errcode = '42501'; end $$;
create trigger tg_eventos_inmutable   before update or delete on eventos             for each row execute function fn_solo_insercion();
create trigger tg_versiones_inmutable before update or delete on versiones_evidencia for each row execute function fn_solo_insercion();
-- archivos: solo se permite marcar eliminado_en (retiro); el resto es inmutable
create function fn_archivo_inmutable() returns trigger language plpgsql as $$
begin
  if (new.sha256, new.ruta_storage, new.bytes, new.version_id) is distinct from (old.sha256, old.ruta_storage, old.bytes, old.version_id) then
    raise exception 'ARCHIVO_INMUTABLE' using errcode = '42501';
  end if;
  return new;
end $$;
create trigger tg_archivos_inmutable before update on archivos for each row execute function fn_archivo_inmutable();

-- ---------- Funciones de transición (solo service_role) ----------
create function registrar_evento(p_serv uuid, p_actor uuid, p_tipo text, p_obj_t text, p_obj text, p_datos jsonb)
returns void language sql set search_path = public as $$
  insert into eventos(servicio_id, actor_id, tipo, objeto_tipo, objeto_id, datos)
  values (p_serv, p_actor, p_tipo, p_obj_t, p_obj, p_datos);
$$;

create function crear_servicio(p_cliente uuid, p_prestador uuid, p_oficio smallint, p_sector smallint, p_desc text)
returns uuid language plpgsql security definer set search_path = public as $$
declare v uuid;
begin
  if p_cliente = p_prestador then raise exception 'PARTES_IGUALES' using errcode = '23514'; end if;
  if not exists (select 1 from prestadores where perfil_id = p_prestador and publicado and retirado_en is null) then
    raise exception 'NO_ENCONTRADO' using errcode = 'P0002';
  end if;
  insert into servicios(cliente_id, prestador_id, oficio_id, sector_id, descripcion)
    values (p_cliente, p_prestador, p_oficio, p_sector, p_desc) returning id into v;
  perform registrar_evento(v, p_cliente, 'servicio_creado', 'servicio', v::text, null);
  return v;
end $$;

-- rechazar (prestador) o cancelar (cliente) un servicio aún solicitado
create function cerrar_solicitud(p_serv uuid, p_actor uuid, p_estado estado_servicio) returns void
language plpgsql security definer set search_path = public as $$
declare s servicios;
begin
  select * into s from servicios where id = p_serv for update;
  if not found then raise exception 'NO_ENCONTRADO' using errcode = 'P0002'; end if;
  if (p_estado = 'rechazado' and p_actor <> s.prestador_id) or (p_estado = 'cancelado' and p_actor <> s.cliente_id) then
    raise exception 'PROHIBIDO' using errcode = '42501'; end if;
  if s.estado_servicio <> 'solicitado' or p_estado not in ('rechazado','cancelado') then
    raise exception 'CONFLICTO_ESTADO' using errcode = '55000'; end if;
  update servicios set estado_servicio = p_estado where id = p_serv;
  perform registrar_evento(p_serv, p_actor, 'servicio_' || p_estado, 'servicio', p_serv::text, null);
end $$;

create function aceptar_servicio(p_serv uuid, p_actor uuid) returns void
language plpgsql security definer set search_path = public as $$
declare s servicios;
begin
  select * into s from servicios where id = p_serv for update;
  if not found then raise exception 'NO_ENCONTRADO' using errcode = 'P0002'; end if;
  if s.prestador_id <> p_actor then raise exception 'PROHIBIDO' using errcode = '42501'; end if;
  if s.estado_servicio <> 'solicitado' then raise exception 'CONFLICTO_ESTADO' using errcode = '55000'; end if;
  update servicios set estado_servicio = 'aceptado', aceptado_en = now() where id = p_serv;
  perform registrar_evento(p_serv, p_actor, 'servicio_aceptado', 'servicio', p_serv::text, null);
end $$;

-- p_archivos: [{"momento":"antes","orden":1,"ruta":"...","bytes":1,"ancho":1,"alto":1,"sha256":"..."}]
-- La API recodifica cada imagen, calcula su SHA-256 y la sube a Storage ANTES de llamar a esta función;
-- si la función falla, la API borra los objetos subidos (compensación, E25).
create function crear_version(p_serv uuid, p_actor uuid, p_archivos jsonb) returns smallint
language plpgsql security definer set search_path = public as $$
declare s servicios; v_num smallint; v_id uuid; v_manif text; n_antes int; n_desp int;
begin
  select * into s from servicios where id = p_serv for update;          -- serializa con revisar() (E18)
  if not found then raise exception 'NO_ENCONTRADO' using errcode = 'P0002'; end if;
  if s.prestador_id <> p_actor then raise exception 'PROHIBIDO' using errcode = '42501'; end if;
  if s.estado_servicio <> 'aceptado' then raise exception 'CONFLICTO_ESTADO' using errcode = '55000'; end if;
  select count(*) filter (where x->>'momento' = 'antes'), count(*) filter (where x->>'momento' = 'despues')
    into n_antes, n_desp from jsonb_array_elements(p_archivos) x;
  if n_antes not between 1 and 3 or n_desp not between 1 and 3 then
    raise exception 'VALIDACION_CANTIDAD_IMAGENES' using errcode = '22023';
  end if;
  select string_agg(x->>'sha256', '' order by x->>'momento', (x->>'orden')::int) into v_manif
    from jsonb_array_elements(p_archivos) x;
  v_num := coalesce(s.version_vigente, 0) + 1;
  insert into versiones_evidencia(servicio_id, numero, creada_por, manifiesto_sha256)
    values (p_serv, v_num, p_actor, encode(digest(v_manif, 'sha256'), 'hex')) returning id into v_id;
  insert into archivos(version_id, momento, orden, ruta_storage, mime, bytes, ancho_px, alto_px, sha256)
    select v_id, (x->>'momento')::momento_foto, (x->>'orden')::smallint, x->>'ruta', 'image/jpeg',
           (x->>'bytes')::int, (x->>'ancho')::smallint, (x->>'alto')::smallint, x->>'sha256'
    from jsonb_array_elements(p_archivos) x;
  update servicios set version_vigente = v_num, estado_evidencia = 'registrado' where id = p_serv;  -- no hereda confirmación
  perform registrar_evento(p_serv, p_actor, 'evidencia_cargada', 'version', v_id::text, jsonb_build_object('numero', v_num));
  return v_num;
end $$;

create function revisar(p_serv uuid, p_actor uuid, p_version smallint, p_tipo tipo_revision, p_texto text)
returns uuid language plpgsql security definer set search_path = public as $$
declare s servicios; v_vid uuid; r_id uuid;
begin
  select * into s from servicios where id = p_serv for update;
  if not found then raise exception 'NO_ENCONTRADO' using errcode = 'P0002'; end if;
  if s.cliente_id <> p_actor then raise exception 'PROHIBIDO' using errcode = '42501'; end if;
  if s.version_vigente is null then raise exception 'CONFLICTO_ESTADO' using errcode = '55000'; end if;
  if p_version <> s.version_vigente then raise exception 'VERSION_NO_VIGENTE' using errcode = '55000'; end if;
  if p_tipo = 'confirmacion' and s.estado_evidencia = 'confirmado' then
    raise exception 'CONFLICTO_ESTADO' using errcode = '55000';        -- ya confirmada
  end if;
  select id into v_vid from versiones_evidencia where servicio_id = p_serv and numero = p_version;
  insert into revisiones(servicio_id, version_id, autor_id, tipo, texto)
    values (p_serv, v_vid, p_actor, p_tipo, p_texto) returning id into r_id;
  update servicios set estado_evidencia = case p_tipo when 'confirmacion' then 'confirmado'::estado_evidencia
                                                      else 'observado'::estado_evidencia end
   where id = p_serv;
  perform registrar_evento(p_serv, p_actor, 'revision_' || p_tipo, 'revision', r_id::text,
                           jsonb_build_object('version', p_version));
  return r_id;
end $$;

create function replicar(p_rev uuid, p_actor uuid, p_texto text) returns uuid
language plpgsql security definer set search_path = public as $$
declare r revisiones; s servicios; rep uuid;
begin
  select * into r from revisiones where id = p_rev;
  if not found then raise exception 'NO_ENCONTRADO' using errcode = 'P0002'; end if;
  select * into s from servicios where id = r.servicio_id for update;
  if s.prestador_id <> p_actor then raise exception 'PROHIBIDO' using errcode = '42501'; end if;
  if r.tipo <> 'observacion' then raise exception 'CONFLICTO_ESTADO' using errcode = '55000'; end if;
  insert into replicas(revision_id, autor_id, texto) values (p_rev, p_actor, p_texto) returning id into rep; -- UNIQUE → 23505
  if s.estado_evidencia = 'observado' and r.version_id = (select id from versiones_evidencia
       where servicio_id = s.id and numero = s.version_vigente) then
    update servicios set estado_evidencia = 'con_replica' where id = s.id;
  end if;
  perform registrar_evento(s.id, p_actor, 'replica', 'replica', rep::text, null);
  return rep;
end $$;

create function valorar(p_serv uuid, p_actor uuid, p_estrellas smallint, p_comentario text) returns uuid
language plpgsql security definer set search_path = public as $$
declare s servicios; v_vid uuid; val uuid;
begin
  select * into s from servicios where id = p_serv for update;
  if not found then raise exception 'NO_ENCONTRADO' using errcode = 'P0002'; end if;
  if s.cliente_id <> p_actor then raise exception 'PROHIBIDO' using errcode = '42501'; end if;
  if p_estrellas is null or p_estrellas not between 1 and 5 then
    raise exception 'VALIDACION' using errcode = '22023'; end if;
  if s.version_vigente is null then raise exception 'CONFLICTO_ESTADO' using errcode = '55000'; end if;
  select id into v_vid from versiones_evidencia where servicio_id = p_serv and numero = s.version_vigente;
  insert into valoraciones(servicio_id, cliente_id, version_id, estrellas, comentario)
    values (p_serv, p_actor, v_vid, p_estrellas, p_comentario) returning id into val;  -- UNIQUE → 23505 → DUPLICADO
  perform registrar_evento(p_serv, p_actor, 'valoracion', 'valoracion', val::text, null);
  return val;
end $$;

-- Resolución de retiro por un administrador: oculta de inmediato y fija el plazo de 30 días.
create function resolver_retiro(p_sol uuid, p_admin uuid, p_estado estado_retiro, p_resolucion text) returns void
language plpgsql security definer set search_path = public as $$
declare r solicitudes_retiro; v_ahora timestamptz := now();
begin
  if not exists (select 1 from perfiles where id = p_admin and rol = 'admin') then
    raise exception 'PROHIBIDO' using errcode = '42501'; end if;
  select * into r from solicitudes_retiro where id = p_sol for update;
  if not found then raise exception 'NO_ENCONTRADO' using errcode = 'P0002'; end if;
  if r.estado <> 'pendiente' or p_estado = 'pendiente' then raise exception 'CONFLICTO_ESTADO' using errcode = '55000'; end if;
  update solicitudes_retiro
     set estado = p_estado, resuelta_por = p_admin, resolucion = p_resolucion, resuelta_en = v_ahora,
         eliminar_antes_de = case when p_estado = 'aceptada' then v_ahora + interval '30 days' end
   where id = p_sol;
  if p_estado = 'aceptada' then
    case r.objeto_tipo
      when 'valoracion' then update valoraciones set publicado = false where id = r.objeto_id;
      when 'servicio'   then update servicios    set publicado = false where id = r.objeto_id;
      when 'archivo'    then update archivos     set eliminado_en = v_ahora where id = r.objeto_id;
      when 'perfil'     then update prestadores  set retirado_en = v_ahora where perfil_id = r.objeto_id;
      else null;  -- 'revision': se oculta con el servicio; texto se elimina en el job de 30 días
    end case;
  end if;
  perform registrar_evento(null, p_admin, 'retiro_' || p_estado, 'solicitud_retiro', p_sol::text,
                           jsonb_build_object('objeto_tipo', r.objeto_tipo));
end $$;

-- Las funciones SECURITY DEFINER no deben poder invocarse por RPC con un p_actor ajeno.
revoke execute on all functions in schema public from public;
do $$ begin
  execute 'revoke execute on all functions in schema public from anon, authenticated';
  execute 'grant execute on function crear_servicio(uuid,uuid,smallint,smallint,text), cerrar_solicitud(uuid,uuid,estado_servicio),
           aceptar_servicio(uuid,uuid), crear_version(uuid,uuid,jsonb), revisar(uuid,uuid,smallint,tipo_revision,text),
           replicar(uuid,uuid,text), valorar(uuid,uuid,smallint,text), resolver_retiro(uuid,uuid,estado_retiro,text)
           to service_role';
end $$;

-- ---------- Vistas de lectura pública (columnas limitadas; se ejecutan con permisos del dueño) ----------
create view v_prestadores_publicos as
select p.perfil_id, pf.nombre_visible, p.descripcion,
       array_agg(distinct o.codigo) filter (where o.codigo is not null) as oficios,
       array_agg(distinct c.sector_id) filter (where c.sector_id is not null) as sectores
from prestadores p join perfiles pf on pf.id = p.perfil_id
left join prestador_oficios po on po.prestador_id = p.perfil_id left join oficios o on o.id = po.oficio_id
left join coberturas c on c.prestador_id = p.perfil_id
where p.publicado and p.retirado_en is null
group by p.perfil_id, pf.nombre_visible, p.descripcion;

create view v_trabajos_publicos as
select s.id as servicio_id, s.prestador_id, o.codigo as oficio, s.estado_evidencia, s.version_vigente, s.creado_en
from servicios s join oficios o on o.id = s.oficio_id
join prestadores p on p.perfil_id = s.prestador_id and p.publicado and p.retirado_en is null
where s.publicado and s.estado_evidencia <> 'sin_evidencia';      -- sin descripcion ni cliente_id

create view v_valoraciones_publicas as
select v.servicio_id, v.estrellas, v.comentario, v.creada_en, pf.nombre_visible as autor
from valoraciones v join v_trabajos_publicos t on t.servicio_id = v.servicio_id
join perfiles pf on pf.id = v.cliente_id
where v.publicado;

create view v_resumen_prestador as                                    -- R24 / RN24
select p.perfil_id,
       (select round(avg(v.estrellas), 1) from valoraciones v join servicios s on s.id = v.servicio_id
         where s.prestador_id = p.perfil_id and v.publicado and s.publicado) as promedio,
       (select count(*) from valoraciones v join servicios s on s.id = v.servicio_id
         where s.prestador_id = p.perfil_id and v.publicado and s.publicado) as n_valoraciones,
       (select count(*) from servicios s where s.prestador_id = p.perfil_id and s.publicado
         and s.estado_evidencia <> 'sin_evidencia') as trabajos_registrados,
       (select count(*) from servicios s where s.prestador_id = p.perfil_id and s.publicado
         and s.estado_evidencia = 'confirmado') as trabajos_confirmados
from prestadores p where p.publicado and p.retirado_en is null;

-- ---------- RLS: tablas base solo para las partes; sin políticas de escritura ----------
alter table perfiles            enable row level security;
alter table prestadores         enable row level security;
alter table prestador_oficios   enable row level security;
alter table coberturas          enable row level security;
alter table servicios           enable row level security;
alter table versiones_evidencia enable row level security;
alter table archivos            enable row level security;
alter table revisiones          enable row level security;
alter table replicas            enable row level security;
alter table valoraciones        enable row level security;
alter table eventos             enable row level security;
alter table solicitudes_retiro  enable row level security;
alter table clasificaciones     enable row level security;

create policy perfil_propio     on perfiles    for select to authenticated using (id = auth.uid());
create policy prestador_propio  on prestadores for select to authenticated using (perfil_id = auth.uid());
create policy servicio_partes   on servicios   for select to authenticated using (auth.uid() in (cliente_id, prestador_id));
create policy version_partes    on versiones_evidencia for select to authenticated
  using (exists (select 1 from servicios s where s.id = servicio_id and auth.uid() in (s.cliente_id, s.prestador_id)));
create policy archivo_partes    on archivos for select to authenticated
  using (exists (select 1 from versiones_evidencia v join servicios s on s.id = v.servicio_id
                 where v.id = version_id and auth.uid() in (s.cliente_id, s.prestador_id)));
create policy revision_partes   on revisiones for select to authenticated
  using (exists (select 1 from servicios s where s.id = servicio_id and auth.uid() in (s.cliente_id, s.prestador_id)));
create policy replica_partes    on replicas for select to authenticated
  using (exists (select 1 from revisiones r join servicios s on s.id = r.servicio_id
                 where r.id = revision_id and auth.uid() in (s.cliente_id, s.prestador_id)));
create policy valoracion_partes on valoraciones for select to authenticated
  using (exists (select 1 from servicios s where s.id = servicio_id and auth.uid() in (s.cliente_id, s.prestador_id)));
create policy retiro_propio     on solicitudes_retiro for select to authenticated using (solicitante_id = auth.uid());
-- eventos y clasificaciones: sin políticas → solo service_role.
-- oficios y sectores: catálogo público sin RLS.

grant select on v_prestadores_publicos, v_trabajos_publicos, v_valoraciones_publicas, v_resumen_prestador
  to anon, authenticated;

-- Storage (bucket privado 'evidencias'): sin políticas para anon/authenticated sobre storage.objects;
-- la API emite URL firmadas de 60 s tras verificar permisos (E14, E24).
