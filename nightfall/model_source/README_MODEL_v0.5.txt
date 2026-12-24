Nightfall Regalia v0.5 布モデル
Blockbench: Nightfall_Regalia_Full.bbmodel（全身）
各部位別 .bbmodel と共通テクスチャ nightfall_regalia.png を収録。
可動関節の名前、階層とピボットを保ったまま編集してください。
sleeveFitRight・sleeveFitLeft はスリムスキン用の幅調整子ボーンです。
モデル生成コード generate.py は、実行先の同階層に Nightfall_Regalia_Armor/assets/nightfall/{geo,textures/armor,animations} と blockbench を作った上で実行する開発用Pythonスクリプトです（Pillow必要）。
GLBは3Dプレビュー用（標準幅、固定テストアニメーション）で、MODではGeckoLib形式JSONを使用します。
実機では移動速度や姿勢に反応するJavaの関節制御を使用します。
