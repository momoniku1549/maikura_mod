Noir Commander — 腕掛けドレープ v0.17 (v0.2原案)
Nightfall Regalia / Forge 1.20.1 向けモデリング試作。
v0.1から左右の肩布を延長し、前腕の手前までかぶせた。
肩から裾までの背面の輪郭をほぼ直線に変更し、腰の絞りを解除。
前を開け、軍服・ベルト・手先を見せる。銀チェーンと深緑の裏地は維持。
肩章等は前案と同様、布との干渉防止のため省略。

静止3D: Noir_Commander_DrapedMantle_v0.17.glb
衣装のみ: Noir_Commander_DrapedMantle_Clothing_v0.17.glb
編集用: Noir_Commander_DrapedMantle_v0.17.blend
プレビュー: Noir_Commander_DrapedMantle_v0.17_Preview.png
モデル生成元: Atlas、Geometry、Parts、create_attire.py、export_blender.py
腕上げ試作の形状: Noir_Commander_Posed_Geometry.json
静止・試作用モデルにはGLBと編集可能なBlendを同梱。
実ゲーム用はtools/build_wearable_meshes.pyで生成するNFW2共有頂点形式。
DrapedMantleMotion.java、DrapedMantleSurface.javaが実際の腕・脚・胴体の姿勢を利用して布を変形。
表地と裏地は共通の基準面で移動する。肩縁の重複装飾は削除。
CPUによる20ポーズの頂点干渉検査を実施済み。全ての実機ポーズの完全な干渉防止は未確認。
