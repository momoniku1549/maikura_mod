"""Validate the rapier-matched resource copied into the game and baked streams."""
from pathlib import Path
import json
import math
import struct

root = Path(__file__).resolve().parents[1]
assets = root / "src/main/resources/assets/nightfall_weapons_test"
model = root / "model_source/star_dagger"
data = (assets / "meshes/star_dagger.nfm").read_bytes()
assert data == (model / "Nightfall_Star_Dagger.nfm").read_bytes()
assert (assets / "textures/item/star_dagger.png").read_bytes() == (model / "Nightfall_Star_Dagger_Atlas.png").read_bytes()
magic, groups = struct.unpack_from(">II", data)
assert magic == 0x4e464d31 and groups == 2
offset = 8
counts = []
lo, hi = [float("inf")]*3, [-float("inf")]*3
for _ in range(groups):
    n = struct.unpack_from(">I", data, offset)[0]
    offset += 4
    counts.append(n)
    assert n % 4 == 0 and 0 < n <= 18000
    for _ in range(n):
        v = struct.unpack_from(">8f", data, offset)
        offset += 32
        assert all(math.isfinite(x) for x in v)
        assert all(0 <= x <= 1 for x in v[3:5])
        assert abs(sum(x*x for x in v[5:])-1) < .001
        for j in range(3):
            lo[j] = min(lo[j], v[j])
            hi[j] = max(hi[j], v[j])
assert offset == len(data)
assert counts == [4480, 768]
assert sum(counts) == 1312*4
assert all(abs(a-b)<1e-6 for a,b in zip(lo,[-.162,-.226,-.047]))
assert all(abs(a-b)<1e-6 for a,b in zip(hi,[.162,.82,.047]))
base = json.loads((assets / "models/item/catalyst.json").read_text())
assert base["overrides"][-1]["model"] == "nightfall_weapons_test:item/catalyst_star"
assert base["overrides"][-1]["predicate"]["nightfall_weapons_test:star"] == 1
star = json.loads((assets / "models/item/catalyst_star.json").read_text())
assert star["parent"] == "builtin/entity"
for mode in ("gui","ground","fixed"):
    assert base["display"][mode] == star["display"][mode]
print("PASS: rapier-matched NFM/atlas, two opaque streams, 1312 quads, finite positions/unit normals/UV, bounds, display override and unchanged non-held transforms.")
