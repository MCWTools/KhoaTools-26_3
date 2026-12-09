"""Builds OreGen tables (ore placed features in vanilla generation order) from the worldgen data inside a Minecraft jar.

Usage: python -I oregen_tables.py <label> <jar> <out.json>
The feature order follows net.minecraft.world.level.biome.FeatureSorter (topological sort of every biome's feature list).
"""
import json, sys, zipfile, collections

NETHER = ["nether_wastes", "soul_sand_valley", "crimson_forest", "warped_forest", "basalt_deltas"]
END = ["the_end", "small_end_islands", "end_midlands", "end_highlands", "end_barrens"]
SKIP = set(END) | {"the_void"}
ORE_TYPES = {"minecraft:ore", "minecraft:scattered_ore"}


def load(jar):
    z = zipfile.ZipFile(jar)
    pre = "data/minecraft/worldgen/"
    def read(sub):
        out = {}
        for n in z.namelist():
            if n.startswith(pre + sub + "/") and n.endswith(".json"):
                out[n[len(pre + sub) + 1:-5]] = json.loads(z.read(n))
        return out
    configured = read("configured_feature") or read("feature")
    return read("biome"), read("placed_feature"), configured


def sort_features(biome_names, biomes):
    """FeatureSorter.buildFeaturesPerStep. Returns list per step of feature ids in order."""
    index_of = {}
    graph = collections.OrderedDict()  # (step, idx) -> ordered set of successors
    def key(step, name):
        return (step, index_of.setdefault(name, len(index_of)))
    names = {}
    max_steps = 0
    for b in biome_names:
        steps = biomes[b]["features"]
        max_steps = max(max_steps, len(steps))
        prev = []
        for s, lst in enumerate(steps):
            for f in lst:
                f = f.replace("minecraft:", "")
                k = key(s, f)
                names[k] = f
                prev.append(k)
        for i, k in enumerate(prev):
            succ = graph.setdefault(k, set())
            if i < len(prev) - 1:
                succ.add(prev[i + 1])
    visited, progress, out = set(), set(), []
    def dfs(k):
        if k in progress:
            raise RuntimeError("cycle")
        if k in visited:
            return
        progress.add(k)
        for n in sorted(graph.get(k, ())):
            dfs(n)
        progress.discard(k)
        visited.add(k)
        out.append(k)
    for k in sorted(graph):
        if k not in visited:
            dfs(k)
    out.reverse()
    steps = [[] for _ in range(max_steps)]
    for k in out:
        steps[k[0]].append(names[k])
    return steps


def build(label, jar):
    biomes, placed, configured = load(jar)
    result = {"version": label, "dimensions": {}}
    for dim, members in (("overworld", [b for b in sorted(biomes) if b not in NETHER and b not in SKIP]), ("nether", NETHER)):
        members = [m for m in members if m in biomes]
        steps = sort_features(members, biomes)
        feats = []
        for s, lst in enumerate(steps):
            for i, f in enumerate(lst):
                p = placed.get(f)
                if p is None:
                    continue
                feat = p["feature"]
                if isinstance(feat, str):
                    cfg = configured.get(feat.replace("minecraft:", ""))
                else:
                    cfg = feat
                if cfg is None or cfg["type"] not in ORE_TYPES:
                    continue
                in_biomes = [m for m in members if any(f in [x.replace("minecraft:", "") for x in lst2] for lst2 in biomes[m]["features"])]
                c = cfg.get("config", cfg)
                blocks = []
                for t in c["targets"]:
                    st = t["state"]
                    blocks.append((st["Name"] if isinstance(st, dict) else st).replace("minecraft:", ""))
                feats.append({
                    "id": f, "step": s, "index": i,
                    "type": cfg["type"].replace("minecraft:", ""), "size": c["size"], "discard": c["discard_chance_on_air_exposure"],
                    "blocks": blocks, "placement": p["placement"],
                    "biomes": "all" if len(in_biomes) == len(members) else in_biomes,
                })
        result["dimensions"][dim] = {"stepSizes": [len(x) for x in steps], "features": feats}
    return result


if __name__ == "__main__":
    label, jar, out = sys.argv[1:4]
    data = build(label, jar)
    with open(out, "w", encoding="utf-8") as fh:
        json.dump(data, fh, separators=(",", ":"))
    for dim, d in data["dimensions"].items():
        print(dim, len(d["features"]), "ore features; step sizes", d["stepSizes"])
        for f in d["features"]:
            print("  ", f["step"], f["index"], f["id"], f["type"], "biomes=" + (f["biomes"] if isinstance(f["biomes"], str) else str(len(f["biomes"]))))
