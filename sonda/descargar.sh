#!/usr/bin/env bash
# Descarga una vez cada fichero de CelesTrak. Sin reintentos: su política pide parar ante cualquier respuesta que no sea 200.
set -euo pipefail
destino=${1:?carpeta de destino}
mkdir -p "$destino"
gp="https://celestrak.org/NORAD/elements/gp.php"

bajar() { # nombre, dirección, tamaño máximo
  local nombre=$1 direccion=$2 maximo=$3 r codigo bytes segundos
  r=$(curl --silent --show-error --compressed --proto '=https' --max-time 120 --max-filesize "$maximo" \
    --user-agent "conjunction-research/0.1" --output "$destino/$nombre.parcial" \
    --write-out '%{http_code} %{size_download} %{time_total}' "$direccion") || {
    echo "| $nombre | error de red |  |  |"
    return 1
  }
  read -r codigo bytes segundos <<<"$r"
  echo "| $nombre | $codigo | $bytes | $segundos |"
  if [ "$codigo" != 200 ]; then
    head -c 300 "$destino/$nombre.parcial" >&2
    return 1
  fi
  mv "$destino/$nombre.parcial" "$destino/$nombre"
}

echo "| Fichero | Respuesta | Bytes recibidos | Segundos |"
echo "|---|---:|---:|---:|"
bajar activos.csv "$gp?GROUP=active&FORMAT=csv" 30000000
bajar restos.csv "$gp?NAME=DEB&FORMAT=csv" 30000000
bajar cohetes.csv "$gp?NAME=R%2FB&FORMAT=csv" 30000000
bajar satcat.csv "https://celestrak.org/pub/satcat.csv" 30000000
bajar socrates.csv "https://celestrak.org/SOCRATES/sort-minRange.csv" 60000000
