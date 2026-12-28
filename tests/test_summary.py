import io
import unittest
import zipfile
from tools.resumo import summarize


def report(rows):
    f = io.BytesIO()
    with zipfile.ZipFile(f, "w") as z:
        z.writestr("Sessao.csv", "elapsed_ms,available_MiB,battery_temp_deciC,lowMemory\n"+rows)
        z.writestr("Leituras.jsonl", '{"app":"a","app_Pss":"2048 kB"}\n'
                   '{"app":"b","app_Pss":"65536 kB"}\n{"app":"a","app_Pss":"4096 kB"}\n')
    return f


class SummaryTest(unittest.TestCase):
    def test_filter(self):
        r = summarize(report("1000,1200,327,false\n6000,900,,true\n11000,1000,331,false"), "a")
        self.assertEqual(r, dict(amostras=3, intervalo_s=10, ram_disponivel_min_MiB=900,
                                 bateria_max_C=33.1, alertas_de_memoria=1,
                                 amostras_pss=2, pss_mediana_MiB=3, pss_max_MiB=4))

    def test_missing(self):
        r = summarize(report("1,100,-1,false"), "unknown")
        self.assertIsNone(r["pss_max_MiB"])
        self.assertIsNone(r["bateria_max_C"])

    def test_invalid(self):
        for rows in ("", "1,2", "2,1,,true\n1,2,,false"):
            with self.assertRaises(ValueError):
                summarize(report(rows))
