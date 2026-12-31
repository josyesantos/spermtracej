# Compilação independente / Reproducible build

## Português

1. Use uma cópia nova da fonte e Python 3 com zlib. Ambiente verificado Linux x86-64, OpenJDK 21.0.13.1 e ECJ 3.38.0. Use Java e javac no PATH.
2. Confira **04_INSUMOS_FIXADOS.csv** e **05_AVISOS.csv**. Em uma pasta separada, use os insumos exatos por tamanho e SHA-256. Se precisar buscá-los, o script acquire.py requer os CSVs e fontTools. Os URLs de origem podem mudar; preserve o hash fixado. ECJ e ImageJ são entradas externas de compilação e não entram no JAR.
3. Coloque **ij.jar** e **ecj.jar** em **build-inputs/deps/**. Coloque os três TTF fixados em **build-inputs/resources/fonts/**. A compilação local confere os avisos, os insumos e o SHA-512 de ECJ.
4. Execute **sh build.sh** sem rede e com **build/** ausente. O script verifica a API Java 8 com javac --release 8, compila com ECJ e grava **build/SpermTraceJ_0.9.0.jar**. O nome deriva de Implementation-Version no manifesto. O sublinhado permite a descoberta do plugin no ImageJ. Compare o SHA-256 com o manifesto da entrega.

O ZIP JAR usa caminhos ordenados, data de entrada fixada, compressão de nível 9, modo 0644 e manifesto primeiro. Os ambientes de teste devem usar perfis temporários de Fiji e arquivos sintéticos. A compatibilidade de API e o formato da classe não comprovam execução com Java 8 real.

## English

1. Use a fresh source copy and Python 3 with zlib. The verified environment is x86-64 Linux, OpenJDK 21.0.13.1 and ECJ 3.38.0. Put java and javac on PATH.
2. Consult **04_INSUMOS_FIXADOS.csv** and **05_AVISOS.csv**. Stage the exact inputs in a separate directory and match their size and SHA-256. If you need to fetch them, acquire.py requires the CSV files and fontTools. Upstream URLs can change; keep the pinned checksum. ECJ and ImageJ are external build inputs and are not bundled in the JAR.
3. Place **ij.jar** and **ecj.jar** in **build-inputs/deps/**. Place the three pinned TTFs in **build-inputs/resources/fonts/**. The local build checks the notices, inputs and ECJ SHA-512.
4. Run **sh build.sh** offline with no **build/** directory. It checks the Java 8 API with javac --release 8, compiles with ECJ and writes **build/SpermTraceJ_0.9.0.jar**. The name comes from Implementation-Version in the manifest. The underscore allows ImageJ to discover the plugin. Compare the SHA-256 with the delivery manifest.

The JAR ZIP uses sorted paths, fixed entry dates, compression level 9, mode 0644 and a manifest first. Use temporary Fiji profiles and synthetic files when testing. API and class-file compatibility do not replace a test on a Java 8 runtime.

Execução técnica verificada com OpenJDK 21 e ImageJ 1.54q99. A compilação verifica a API Java 8. A execução em Java 8 não foi testada.

Runtime checks used OpenJDK 21 and ImageJ 1.54q99. The build checks the Java 8 API. Execution on Java 8 has not been tested.

[Escopo / License scope](LICENSES_SCOPE.md) · [GPL](LICENSE)
