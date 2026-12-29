create extension if not exists btree_gist;

-- Lo ya dicho. Se rellena en cada pasada desde la rama «bitacora»: aquí no nace nada.
create table pasada (
  inicio  timestamptz primary key,
  resumen jsonb not null
);

create table prediccion (
  pasada              timestamptz not null references pasada,
  alerta              text        not null,
  principal           integer     not null,
  otro                integer     not null,
  tca                 timestamptz not null,
  distancia_km        real        not null,
  radial_km           real        not null,
  transversal_km      real        not null,
  normal_km           real        not null,
  velocidad_kms       real        not null,
  edad_principal_dias real        not null,
  edad_otro_dias      real        not null,
  radio_m             real        not null,
  x_km                real        not null,
  y_km                real        not null,
  cxx_km2             real        not null,
  cxy_km2             real        not null,
  cyy_km2             real        not null,
  probabilidad        real check (probabilidad between 0 and 1),
  peor_caso           real check (peor_caso between 0 and 1),
  propuesta           text        not null check (propuesta in ('MANIOBRA', 'VIGILAR', 'DESCARTAR')),
  motivos             text        not null,
  metodo              text        not null,
  primary key (alerta, pasada)
);

-- Qué se decía de cada alerta en cada momento. PostgreSQL rechaza dos versiones vigentes a la vez.
create table version (
  alerta   text        not null,
  vigencia tstzrange   not null,
  pasada   timestamptz not null,
  primary key (alerta, vigencia without overlaps),
  foreign key (alerta, pasada) references prediccion (alerta, pasada)
);

-- Lo que dice esta pasada. Pasa a la historia cuando se publica, no antes.
create table hoy (like prediccion including constraints including indexes);

-- Resúmenes que cada paso deja para la publicación.
create table parte (
  nombre    text primary key,
  contenido jsonb not null
);
