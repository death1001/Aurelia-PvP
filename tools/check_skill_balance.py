#!/usr/bin/env python3
"""Check the four real Puffish category files and compute role metrics (stdlib only).

Pass a checkout of pre-change main via --baseline for comparisons and ID checks.
Run at the repository root or pass --root. This is not a game simulation.
"""
import argparse
from collections import defaultdict
from itertools import combinations
import json
from pathlib import Path
import re

TREE = Path('global_packs/required_data/pvp_character_skills/data/pvp_skills/puffish_skills/categories')
ROLES = dict(warrior='weapons', mage='staves', archer='bows', support='weapons')
ATTR = dict(weapons='weapon_damage_bonus', staves='staff_damage_bonus', bows='bow_damage_bonus')
DAMAGE_TAG = re.compile(r'^pvp_dmg_(weapons|staves|bows)_(\d+)(?:_[a-z0-9_]+)?$')
RESIST = 'puffish_attributes:resistance'
MAGIC_RESIST = 'puffish_attributes:magic_resistance'
HP = 'minecraft:generic.max_health'
SPEED = 'minecraft:generic.movement_speed'
SPRINT = 'puffish_attributes:sprinting_speed'
HAIRLINE = 1e-9
RANGE_HIT = dict(warrior=10, mage=22.5, archer=24, support=8)  # Nominal active gross totals
RANGE_ACTIVE = dict(warrior=2, mage=4, archer=3, support=2)
RANGE_CD = dict(warrior=16, mage=16, archer=16, support=22)
# Team stress cases: allied Berserk is an additive category bonus, baseline crit ×1.5.
# Warrior combo targets <=45% HP; Archer target is marked. One case is one hit.
STRESS = dict(warrior=(8.0, .25 + .30, 1.35),
              mage=(4.5, .35 + .30, 1.0),
              archer=(24.0, .30, 1.25),
              support=(8.0, .30, 1.0))
PREREQUISITE = dict(warrior='hp_1', mage='active_2', archer='vel_1', support='hp_1')
EXPECTED_DMG = dict(warrior=(.08, .18, .30), mage=(.07, .15, .25), archer=(.06, .14, .24))

def require(condition, detail):
    if not condition:
        raise AssertionError(detail)

class Tree:
    def __init__(self, root, role, revised):
        self.role = role
        self.revised = revised
        folder = root / TREE / role
        load = lambda fname: json.loads((folder / (fname + '.json')).read_text(encoding='utf-8'))
        self.nodes = load('skills')
        self.defs = load('definitions')
        self.category = load('category')
        self.root = f'root_{role}'
        self.signature = f'{role}_signature'
        self.graph = {sid: set() for sid in self.nodes}
        self.all_edges = set()
        for a, b in load('connections')['normal']['bidirectional']:
            edge = frozenset((a, b))
            require(a in self.nodes and b in self.nodes and a != b and edge not in self.all_edges,
                    f'{role}: invalid or duplicate edge {a} <-> {b}')
            self.all_edges.add(edge)
            self.graph[a].add(b)
            self.graph[b].add(a)
        require(
            self.category['starting_points'] == 1 and self.category['erase_on_death'] and
            self.category['unlocked_by_default'],
            f'{role}: changed selection/reset behavior')
        require({sid for sid, data in self.nodes.items() if data['root']} == {self.root}, f'{role}: single root')
        require(all(node['definition'] in self.defs for node in self.nodes.values()), f'{role}: missing definition')
        require(len({(node['x'], node['y']) for node in self.nodes.values()}) == len(self.nodes),
                f'{role}: overlapping node coordinates')
        self.info = {sid: self.defs[node['definition']] for sid, node in self.nodes.items()}
        self.cost = {sid: info['cost'] for sid, info in self.info.items()}
        require(all(type(value) is int and value > 0 for value in self.cost.values()), f'{role}: positive integer costs')
        require(self.cost[self.root] == 1 and self.connected(set(self.nodes)), f'{role}: reachability or root cost')
        if revised:
            require(self.cost.get(self.signature) == 2 and self.graph[self.signature] == {
                f'{role}_{PREREQUISITE[role]}'}, f'{role}: signature ID/cost/path')
            all_tags, _ = self.rewards([self.signature])
            require(all_tags == {f'pvp_skill_{role}_signature'},
                    f'{role}: wrong signature tag or an active slot is occupied')
            if role in EXPECTED_DMG:
                for i, expected in enumerate(EXPECTED_DMG[role], 1):
                    ids = [f'{role}_dmg_{n}' for n in range(1, i + 1)]
                    require(abs(self.profile(ids)['dmg'] - expected) < HAIRLINE, f'{role} damage tier {i}')
        else:
            require(self.signature not in self.nodes, f'{role}: expected original checkpoint')

    def connected(self, ids):
        if self.root not in ids:
            return False
        queue = [self.root]
        seen = set(queue)
        while queue:
            matches = self.graph[queue.pop()] & ids - seen
            queue.extend(matches)
            seen.update(matches)
        return seen == ids

    def builds(self, budget):
        legal = []
        ids = sorted(set(self.nodes) - {self.root, 'support_active_4'})
        for count in range(min(len(ids), budget - 1) + 1):
            for selection in combinations(ids, count):
                if sum(self.cost[s] for s in selection) + 1 != budget:
                    continue
                if sum('_active_' in s for s in selection) > 3:
                    continue
                complete = set(selection) | {self.root}
                if self.connected(complete):
                    legal.append(complete)
        require(legal, f'{self.role}: no builds at cost {budget}')
        return legal

    def rewards(self, ids):
        tags = set()
        attrs = defaultdict(float)
        for sid in ids:
            for reward in self.info[sid].get('rewards', ()):
                data = reward['data']
                if reward['type'] == 'puffish_skills:tag':
                    tags.add(data['tag'])
                elif reward['type'] == 'puffish_skills:attribute':
                    attrs[(data['attribute'], data['operation'])] += data['value']
        return tags, attrs

    def profile(self, ids):
        tags, attrs = self.rewards(ids)
        bucket = ROLES[self.role]
        dmg_pct = sum(int(m[2]) for t in tags if (m := DAMAGE_TAG.fullmatch(t)) and m[1] == bucket)
        dmg = dmg_pct / 100 + attrs[('playerstats:' + ATTR[bucket], 'addition')]
        hp = 20 + attrs[(HP, 'addition')]
        # Dynamic attributes use ADDITION for flat HP and MULTIPLY_BASE for a ratio.
        # General and matching magic resist feed one DynamicModification.
        def ehp(magic):
            mods = [RESIST, MAGIC_RESIST] if magic else [RESIST]
            flat = sum(attrs[(key, 'addition')] for key in mods)
            ratio = sum(attrs[(key, 'multiply_base')] for key in mods)
            return hp / ((1 - flat / 8) * (1 - ratio))
        return dict(
            dmg=dmg,
            hp=hp,
            ehp=ehp(False),
            magic_ehp=ehp(True),
            speed=1 + attrs[(SPEED, 'multiply_base')],
            sprint=(1 + attrs[(SPEED, 'multiply_base')]) * (1 + attrs[(SPRINT, 'multiply_base')]),
            jumps=1 + int('pvp_parabolic_jump' in tags) + int('pvp_triple_jump' in tags),
            jump_start=(1.10 if 'pvp_parabolic_jump_plus' in tags else .865)
                       if 'pvp_parabolic_jump' in tags else 0,
            bow_speed=1 + attrs[('puffish_attributes:bow_projectile_speed', 'multiply_base')],
            regen=1 + attrs[('puffish_attributes:natural_regeneration', 'multiply_base')],
            leech=attrs[('puffish_attributes:life_steal', 'multiply_base')]
                  + attrs[('puffish_attributes:life_steal', 'addition')] / 8,
        )

def assert_preserved(new, old):
    require(set(new.nodes) == set(old.nodes) | {new.signature}, f'{new.role}: only one new node expected')
    require(set(new.defs) == set(old.defs) | {new.signature}, f'{new.role}: only one new definition expected')
    require(old.all_edges.issubset(new.all_edges) and len(old.all_edges) + 1 == len(new.all_edges),
            f'{new.role}: changed original connections')
    for sid, node in old.nodes.items():
        require(new.nodes[sid] == node and new.cost[sid] == old.cost[sid], f'{new.role}: changed ID/coordinates/cost')
        old_tags, _ = old.rewards([sid])
        new_tags, _ = new.rewards([sid])
        require(old_tags == new_tags, f'{new.role}: changed old reward tags')

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--root', type=Path, default=Path.cwd())
    parser.add_argument('--baseline', type=Path)
    args = parser.parse_args()
    print('专属被动等预算检查；预算均含首次选职的 1 点。')
    print('8 点单击及 8/秒同命中基线；无外来装备/附魔/BUFF，暴击期望 ×1.025。')
    print('角色/版本/预算/方案数/专属方案数/单击无暴击上限/持续期望上限/物理EHP/魔法EHP/走路/疾跑/轻功段数/主动名义总伤/每秒')
    for role in ROLES:
        new = Tree(args.root, role, True)
        baseline = Tree(args.baseline, role, False) if args.baseline else None
        if baseline:
            assert_preserved(new, baseline)
        for budget in (5, 11):
            if budget == 5:
                require(not any(new.signature in b for b in new.builds(3)), f'{role}: passive available too early')
                require(any(new.signature in b for b in new.builds(4)), f'{role}: passive inaccessible at 4 points')
            for label, tree in [('原版', baseline), ('改版', new)]:
                if tree is None:
                    continue
                builds = tree.builds(budget)
                profiles = [tree.profile(b) for b in builds]
                highest = lambda key: max(p[key] for p in profiles)
                max_basic = 8 * (1 + highest('dmg'))
                active = f'{role}_active_{RANGE_ACTIVE[role]}'
                max_active = RANGE_HIT[role] * max(
                    1 + tree.profile(b)['dmg'] if role != 'support' else 1
                    for b in builds if active in b
                )
                num_sig = sum(tree.signature in b for b in builds)
                print(f'{role} {label} {budget:2d} {len(builds):4d} {num_sig:4d} '
                      f'{max_basic:.2f} {max_basic * 1.025:.2f} {highest("ehp"):.2f} {highest("magic_ehp"):.2f} '
                      f'{highest("speed"):.3f}× {highest("sprint"):.3f}× {highest("jumps")} '
                      f'{max_active:.2f} {max_active / RANGE_CD[role]:.2f}')
        raw, additive, multiplier = STRESS[role]
        stress = lambda tree: raw * (1 + max(tree.profile(b)['dmg'] for b in tree.builds(11)) + additive) * multiplier * 1.5
        pre = f'{stress(baseline):.2f} → ' if baseline else ''
        print(f'{role} 团队压力单击（裸伤，不含专属）：{pre}{stress(new):.2f}')
    print('PASS: four reachable signatures and historical compatibility (where baseline supplied).')

if __name__ == '__main__':
    main()
