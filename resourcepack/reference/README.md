# Эталонные модели (присланы пользователем)

`morte.bbmodel` / `common.bbmodel` — Blockbench-экспорт (bedrock box-UV, 64×64)
стандартной фигуры игрока (Steve-пропорции) с наложенным скином демона
(`drowned (1).png` / `husk.png` — те же текстуры, что лежат как
`resourcepack/assets/minecraft/textures/item/demon/{morte,common}.png`).

Геометрия и box-UV раскладка отсюда напрямую перенесены в боевые item-модели
`resourcepack/assets/minecraft/models/item/demon_body_{common,morte}.json`
(генератор — разовый Python-скрипт, не хранится в репозитории) — оба слоя,
базовый + оверлей (hat/jacket/sleeve/pants), с `texture_size: [64, 64]`.

Эти .bbmodel-файлы — справочный материал, не часть сборки ресурспака
(в `pack.mcmeta`/автозагрузку не включаются). Если понадобится более сложная
анимация/риг (не просто единая ItemDisplay-модель) — отталкиваться от этой
геометрии.
