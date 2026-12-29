#!/usr/bin/env bash
# ¿Cuánto cuesta rellenar PostgreSQL en cada pasada desde un año de registro en ficheros?
# Los datos son inventados, con el tamaño esperado: dos pasadas al día y 1.750 alertas en cada una.
set -euo pipefail
trabajo=$(mktemp -d)
registro="$trabajo/registro"
ms() { date +%s%3N; }

psql -q -v ON_ERROR_STOP=1 <<'S'
create extension btree_gist;
create table prediccion (
  pasada timestamptz not null, metodo text not null, principal int not null, otro int not null, tca timestamptz not null,
  distancia_km real not null, radial_km real not null, transversal_km real not null, normal_km real not null,
  velocidad_kms real not null, sigma_radial_km real not null, sigma_transversal_km real not null,
  prob real not null, prob_maxima real not null, decision text not null,
  primary key (principal, otro, tca, pasada));
create table inventada (like prediccion);
insert into inventada
select p, 'regla-1', 40000 + (a % 49), 50000 + (a * 7919) % 30000,
  p + make_interval(secs => 60 + (a * 347) % 604800), random()*5, random()*5, random()*5, random()*5, random()*15,
  random(), random()*20, random()/1e4, random()/1e3, 'vigilar'
from generate_series(0, 729) d
cross join lateral (select timestamptz '2027-01-01 05:00Z' + d * interval '12 hours' p) x
cross join generate_series(1, 1750) a;
S

psql -q -c "\copy (select * from inventada order by pasada, tca) to '$trabajo/todo.csv' csv"
mkdir "$registro"
split -l 1750 -d -a 4 --additional-suffix=.csv "$trabajo/todo.csv" "$registro/"
git -C "$registro" init -q
git -C "$registro" add .
git -C "$registro" -c user.name=sonda -c user.email=sonda@localhost commit -qm registro
git -C "$registro" gc -q

t1=$(ms)
psql -q -v ON_ERROR_STOP=1 -c "\copy prediccion from program 'cat $registro/*.csv' csv"
t2=$(ms)
psql -q -v ON_ERROR_STOP=1 <<'S'
analyze prediccion;
create table version (alerta bigint, vigencia tstzrange, distancia_km real,
  primary key (alerta, vigencia without overlaps));
insert into version
select hashtextextended(principal || '-' || otro || '-' || tca, 0),
  tstzrange(pasada, lead(pasada) over (partition by principal, otro, tca order by pasada)), distancia_km
from prediccion;
S
t3=$(ms)
if psql -q -v ON_ERROR_STOP=1 -c "insert into version select alerta, vigencia, 0 from version limit 1" 2>/dev/null; then
  echo "PostgreSQL ha dejado entrar dos versiones a la vez" >&2
  exit 1
fi

echo "| Medida | Valor |"
echo "|---|---:|"
echo "| Filas de un año | $(psql -qAt -c 'select count(*) from prediccion') |"
echo "| Ficheros CSV | $(find "$registro" -name '*.csv' | wc -l), $(du -sm --exclude=.git "$registro" | cut -f1) MB |"
echo "| Lo que ocupa en git | $(du -sm "$registro/.git" | cut -f1) MB |"
echo "| Cargar el año en PostgreSQL | $((t2 - t1)) ms |"
echo "| Construir la historia sin solapes | $((t3 - t2)) ms |"
echo "| Dos versiones vigentes a la vez | rechazadas |"
