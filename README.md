# Terra Alpina

## [Terra Alpina Alpha19 для Fabric 26.3](releases/Alpha19/Terra-Alpina-Alpha19-Fabric-26.3.jar)

[Изменения и проверка](docs/alpha19-canopies.md) · [SHA-256](releases/Alpha19/SHA256SUMS)

Исходники Alpha19 включают изменения относительно Alpha18. Для полной сборки нужны базовые классы Fabric. В архиве сохранены отдельные инструменты для предыдущих версий.

Исходники мода Minecraft. Общая генерация: `shared-terrain/src/main/java/dev/terraalpina/terrain/`. Настройки мира: `src/main/resources/data/` в выбранном модуле.

## Карта проекта
- `mc1_20_1`: common, Fabric и Forge (JDK 17).
- `mc1_21_1`: common, Fabric, Forge и NeoForge (JDK 21).
- `mc26_3/neoforge`: отдельный Gradle-проект (JDK 25).
- `mc26_3/fabric/src/main`: шотландские биомы; см. ScottishSurface.java и ScottishVegetation.java. Для этой версии Fabric здесь нет отдельного build.gradle, wrapper и полного набора входных файлов. Сборка релиза 0.15.21 Scottish Highlands из этого снимка не подтверждена.

## Сборка после клонирования
Для каждого из шести Gradle-модулей своя папка. Пример PowerShell (не для Fabric 26.3):
```powershell
cd mc1_21_1/fabric
if (!(Test-Path gradle.properties)) { Copy-Item gradle.properties.example gradle.properties }
.\gradlew.bat build
```
Gradle должен видеть нужный JDK. Первая сборка требует зависимостей. Результат при успехе: build/libs/ модуля.

## Границы снимка
JAR-релизы, карты, кэш, тестовые миры, пути к JDK этого ПК и src-extracted не включены. В локальном Git сохранены ресурсы, на которые ссылаются исходники: 20 NBT-шаблонов испытаний и деревень и 6 PNG-текстур листвы (с учётом копий для разных портов). Их происхождение и права на распространение не проверены отдельно. Не отправляй эти ресурсы на внешний сервер и не публикуй, пока автор не подтвердит их происхождение и разрешение. Иконка из дескриптора мода также сохранена. Перед выпуском протестируй нужный порт в игре.

LICENSE скопирован без изменений из mc1_21_1/common/src/main/resources/LICENSE. Gradle Wrapper — сторонний инструмент Gradle.
