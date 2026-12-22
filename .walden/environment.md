# Environment Probes

Release attiva Android: Python, JDK selezionato e adb. Node/Xcode/Swift restano probe diagnostici storici per i target congelati, non prerequisiti dei gate Android. I probe non installano componenti e non avviano build. Un tool assente viene registrato da Walden come probe fallito; non costituisce evidenza di compatibilità.

- python: ["python3", "--version"]
- java: ["java", "--version"]
- verification-java: ["python3", "-B", "tools/toolchain.py", "--java-profile"]
- android-adb: ["adb", "version"]
- node: ["node", "--version"]
- xcode: ["xcodebuild", "-version"]
- swift: ["swift", "--version"]
