# Environment Probes

Toolchain usati dalle future prove Android, web e iOS. I probe non installano componenti e non avviano build. Un tool assente viene registrato da Walden come probe fallito; non costituisce evidenza di compatibilità.

- python: ["python3", "--version"]
- java: ["java", "--version"]
- verification-java: ["python3", "-B", "tools/toolchain.py", "--java-profile"]
- node: ["node", "--version"]
- xcode: ["xcodebuild", "-version"]
- swift: ["swift", "--version"]
