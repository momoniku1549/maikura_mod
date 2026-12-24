Nightfall Regalia v0.13.2 | フードのつなぎ目改良
v0.11の連続布（1243頂点、1166四角形）を左右反転。足首丈と動きは維持。
前面の開き、留め具と脚回避のモーフも反転。隠す腕は着用者の左。
フードは開口部と返し縁のある一枚の連続布（93頂点、78四角形）。
フード上部は頭ボーン、追加した襟布は頭・胴体ボーンのブレンド、襟の下端は胴体に追従。マント・留め具は胴体ボーンに追従する。
Minecraft用JSON: mantle_mesh.json（nightfall_cape_cloth_v4）、hood_mesh.json（nightfall_hood_v2）
布テクスチャ: mantle_weave.png 96×48、hood_weave.png 64×32
Blender: Continuous_Hooded_Mantle.blend
GLB: Continuous_Hooded_Mantle.glb
前面の脚回避の形状キーとCapeWalk/CapeSprint/CapeJump/CapeFall。
実際のMinecraft描画ではJava側で背面角度・揺れを計算。
プレビューは編集用Blenderのマネキンであり、ゲーム実機ではない。
再生成: python source/create_mesh.py、python source/create_hood.py（numpy/Pillow）、blender -b -P source/render_mesh.py
