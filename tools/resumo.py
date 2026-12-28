"""Resumo local de um relatório K56. Não extrai arquivos nem lista aplicativos."""
import argparse
import csv
import io
import json
import re
import statistics
import zipfile


def lines(z, name):
    entries = [i for i in z.infolist() if i.filename == name]
    if len(entries) != 1 or entries[0].file_size > 64 * 1024**2:
        raise ValueError(f"{name} ausente, duplicado ou maior que 64 MiB")
    with z.open(entries[0]) as stream:
        yield from io.TextIOWrapper(stream, encoding="utf-8-sig")


def summarize(path, package=None):
    with zipfile.ZipFile(path) as z:
        rows = list(csv.DictReader(lines(z, "Sessao.csv"), strict=True))
        if not rows or any(None in r or None in r.values() for r in rows):
            raise ValueError("Sessão vazia ou linha incompleta")
        times = [int(r["elapsed_ms"]) for r in rows]
        if times != sorted(times):
            raise ValueError("Ordem temporal inválida")
        ram = [int(r["available_MiB"]) for r in rows]
        temps = [int(r["battery_temp_deciC"]) / 10 for r in rows
                 if r["battery_temp_deciC"] not in ("", "-1")]
        result = dict(amostras=len(rows), intervalo_s=(times[-1]-times[0])/1000,
                      ram_disponivel_min_MiB=min(ram),
                      bateria_max_C=max(temps, default=None),
                      alertas_de_memoria=sum(r["lowMemory"] == "true" for r in rows))
        if package:
            values = []
            for line in lines(z, "Leituras.jsonl"):
                sample = json.loads(line)
                if not isinstance(sample, dict):
                    raise ValueError("Amostra inválida")
                if sample.get("app") == package:
                    match = re.fullmatch(r"(\d+)\s+kB", str(sample.get("app_Pss")))
                    if match:
                        values.append(int(match[1])/1024)
            result.update(amostras_pss=len(values),
                          pss_mediana_MiB=statistics.median(values) if values else None,
                          pss_max_MiB=max(values, default=None))
        return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("zip")
    parser.add_argument("--app", help="Pacote Android exato para filtrar o PSS")
    args = parser.parse_args()
    try:
        print(json.dumps(summarize(args.zip, args.app), indent=2))
    except (OSError, ValueError, RuntimeError, csv.Error, KeyError, zipfile.BadZipFile) as exc:
        parser.error(f"Falha ao ler relatório ({type(exc).__name__}). Confira o ZIP e os campos.")
