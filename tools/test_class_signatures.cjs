'use strict';

// Executes the actual KubeJS startup and server script callbacks; no Forge/JVM simulation.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const root = path.resolve(__dirname, '..');
const DAMAGE = 'net.minecraftforge.event.entity.living.LivingDamageEvent';
const HURT = 'net.minecraftforge.event.entity.living.LivingHurtEvent';
const DIM = 'net.minecraftforge.event.entity.player.PlayerEvent$PlayerChangedDimensionEvent';
const NS = 'aurelia_sig1_';

class Nbt {
    constructor() { this.entries = new Map(); }
    contains(k) { return this.entries.has(k); }
    remove(k) { this.entries.delete(k); }
    getLong(k) { return this.entries.get(k) ?? 0; }
    putLong(k, v) { this.entries.set(k, Number(v)); }
    getDouble(k) { return Number(this.entries.get(k) ?? 0); }
    putDouble(k, v) { this.entries.set(k, Number(v)); }
    getString(k) { return String(this.entries.get(k) ?? ''); }
    putString(k, v) { this.entries.set(k, String(v)); }
    getBoolean(k) { return Boolean(this.entries.get(k)); }
    putBoolean(k, v) { this.entries.set(k, Boolean(v)); }
}
class EpicSource {
    constructor(stack) { this.stack=stack; }
    getUsedItem() { return this.stack; }
}
class Living {}
class Player extends Living {
    constructor(id, team, x, level) {
        super();
        Object.assign(this, {
            uuid: id, team, x, y: 0, z: 0, level, health: 20, maxHealth: 20,
            alive: true, spectator: false, creative: false, unlockedCategories: new Set(),
            unlockedSkills: new Set(), persistentData: new Nbt(),
            tagSet: new Set(), mainHandItem: item('weapons'), offHandItem: item(''),
        });
        this.tags = { contains: k => this.tagSet.has(k), toArray: () => [...this.tagSet] };
    }
    addTag(tag) { this.tagSet.add(tag); }
    removeTag(tag) { this.tagSet.delete(tag); }
    tell() {}
    isAlive() { return this.alive; }
    isSpectator() { return this.spectator; }
    isCreative() { return this.creative; }
    getHealth() { return this.health; }
    getMaxHealth() { return this.maxHealth; }
    isUsingItem() { return false; }
}
class Projectile {
    constructor(owner, x = owner.x, z = owner.z) {
        Object.assign(this, { owner, x, z, y: owner.y, uuid: 'projectile', persistentData: new Nbt() });
    }
    getOwner() { return this.owner; }
}
class Arrow extends Projectile {}
class Trident extends Arrow {}
class Summon extends Living {
    constructor(owner) { super(); this.owner = owner; this.uuid = 'summon'; this.persistentData = new Nbt(); }
    getOwner() { return this.owner; }
}
const Combat = {
    areAllies(a, b) {
        const owner = entity => entity?.getOwner?.() || entity;
        a = owner(a);
        b = owner(b);
        return a.uuid === b.uuid || (!!a.team && a.team === b.team);
    },
};
function item(cat) {
    return { id: cat ? 'test:' + cat : 'minecraft:air',
        isEmpty: () => !cat, hasTag: key => key === 'pvp_skills:' + cat };
}

function createWorld() {
    const players = [];
    const native = new Map();
    const events = { login: [], logout: [], spawn: [], death: [], respawn: [], lock: [] };
    const globals = {};
    const time = { gameTime: 1000 };
    const server = { getOverworld: () => ({ getTime: () => time.gameTime }), playerList: {
        getPlayers: () => ({ size: () => players.length, get: i => players[i] }),
        getPlayer: id => players.find(p => p.uuid === id) ?? null,
    } };
    const level = dim => ({ server, dimension: { toString: () => dim }, isClientSide: () => false, getTime() { return time.gameTime; } });
    let serial = 0;
    const classes = {
        'net.minecraft.server.level.ServerPlayer': Player,
        'net.minecraft.world.entity.player.Player': Player,
        'net.minecraft.world.entity.LivingEntity': Living,
        'net.minecraft.world.entity.projectile.Projectile': Projectile,
        'net.minecraft.world.entity.projectile.AbstractArrow': Arrow,
        'net.minecraft.world.entity.projectile.ThrownTrident': Trident,
        'net.minecraft.world.effect.MobEffects': {},
        'net.minecraft.tags.DamageTypeTags': {},
        'java.util.UUID': { randomUUID: () => 'token-' + (++serial), fromString: v => v },
        'pvp.classskills.core.PvpCombatUtil': Combat,
        'yesman.epicfight.world.damagesource.EpicFightDamageSource': EpicSource,
    };
    const errors = [];
    let clock = 0;
    const startup = vm.createContext({
        Date: { now: () => clock },
        global: globals,
        console: {error: msg => errors.push(msg)},
        ForgeEvents: { onEvent(event, listener) {
            assert.equal(native.has(event), false, 'duplicate startup listener: ' + event);
            native.set(event, listener);
        } },
    });
    const serverRealm = vm.createContext({
        global: globals,
        Java: { loadClass(name) { if (!(name in classes)) throw Error('No test double: ' + name); return classes[name]; } },
        PufferfishSkills: {
            isCategoryUnlocked: (p, c) => p.unlockedCategories.has(c),
            isSkillUnlocked: (p, c, s) => p.unlockedSkills.has(c + ':' + s),
            hasCategory: c => ['warrior', 'mage', 'archer', 'support'].some(r => c === 'pvp_skills:' + r),
            eraseCategory(p, c) {
                p.unlockedCategories.delete(c);
                for (const id of p.unlockedSkills) if (id.startsWith(c + ':')) p.unlockedSkills.delete(id);
            },
            unlockCategory: (p, c) => p.unlockedCategories.add(c),
            getPointsSources: () => ({ size: () => 0 }),
            setPoints: () => {},
            setPointsSilently: () => {},
        },
        PufferfishSkillsEvents: { skillUnlock: () => {}, skillLock: cb => events.lock.push(cb) },
        EntityEvents: { spawned: cb => events.spawn.push(cb), death: (id, cb) => { assert.equal(id, 'minecraft:player'); events.death.push(cb); } },
        PlayerEvents: {
            loggedIn: cb => events.login.push(cb), loggedOut: cb => events.logout.push(cb),
            respawned: cb => events.respawn.push(cb),
        },
        ServerEvents: { commandRegistry: () => {} },
        ItemEvents: { rightClicked: () => {} },
        Text: { of: v => v },
        Item: { of: () => item('weapons') },
    });
    const load = (file, realm) => vm.runInContext(fs.readFileSync(path.join(root, file), 'utf8'), realm, { filename: file });
    load('kubejs/startup_scripts/aurelia_combat_bridge.js', startup);
    assert.equal(vm.runInContext('typeof ForgeEvents', serverRealm), 'undefined');
    assert.equal(native.size, 5);
    // Startup may have registered before the world/server scripts are available.
    assert.doesNotThrow(() => native.get(DAMAGE)({}));
    load('kubejs/server_scripts/aurelia_class_signatures.js', serverRealm);
    load('kubejs/server_scripts/pvp_weapon_damage.js', serverRealm);

    const overworld = level('minecraft:overworld');
    return {
        time, globals, native, level, errors, advance: ms => { clock += ms; },
        p(id, role, x = 0, team = null, pLevel = overworld) {
            const p = new Player(id, team, x, pLevel);
            if (role) {
                p.tagSet.add('pvp_class_' + role);
                p.tagSet.add('pvp_skill_' + role + '_signature');
                p.unlockedCategories.add('pvp_skills:' + role);
                p.unlockedSkills.add('pvp_skills:' + role + ':root_' + role);
                p.unlockedSkills.add('pvp_skills:' + role + ':' + role + '_signature');
            }
            players.push(p);
            return p;
        },
        spawn(e, entityLevel = overworld) { for (const fn of events.spawn) fn({ level: entityLevel, entity: e }); },
        login(p) { for (const fn of events.login) fn({ player: p, entity: p }); },
        logout(p) { for (const fn of events.logout) fn({ player: p, entity: p }); },
        dimension(p) { native.get(DIM)({ entity: p }); },
        loadClassReset() { load('kubejs/server_scripts/pvp_classes_and_reset.js', serverRealm); },
        lock(p, role, id) {
            const categoryId = 'pvp_skills:' + role;
            p.unlockedSkills.delete(categoryId + ':' + id);
            for (const fn of events.lock) fn({ player: p, categoryId, skillId: id });
        },
        death(p) {
            p.alive = false;
            for (const fn of events.death) fn({ entity: p });
        },
        respawn(p, keepData = false) {
            p.alive = true;
            for (const fn of events.respawn) fn({ entity: p, keepData });
        },
        hit(a, v, amount, opts = {}) {
            const { direct = a, msg = 'player', explicit = null, canceled = false, phase = DAMAGE } = opts;
            const event = {
                amount, entity: v, isCanceled: () => canceled,
                source: { getActual: () => a, getImmediate: () => direct, getType: () => msg, is: () => false },
                setAmount(n) { this.amount = n; },
            };
            if (opts.swing) event.source=Object.assign(new EpicSource(opts.swing),event.source);
            if (explicit !== null) a.persistentData.putString('pvp_skill_damage_cat', explicit);
            try { native.get(phase)(event); } finally {
                if (explicit !== null) a.persistentData.remove('pvp_skill_damage_cat');
            }
            return event.amount;
        },
        arrow(owner, id) { const a = new Arrow(owner); a.uuid = id; this.spawn(a); return a; },
    };
}

function eq(actual, expected) {
    if (!Number.isFinite(expected)) assert.equal(actual, expected);
    else assert.ok(Math.abs(actual - expected) < 1e-9, 'expected ' + expected + ', got ' + actual);
}
function test(label, fn) { const w = createWorld(); fn(w); assert.deepEqual(w.errors, []); console.log('PASS ' + label); }
test('Epic Fight PvP uses swing weapon after hand swap through both damage stages', w => {
    const a=w.p('a','warrior'), v=w.p('v',null,1), swing=item('weapons');
    a.mainHandItem=item('bows');
    a.tagSet.add('pvp_dmg_weapons_10');
    const hurt=w.hit(a,v,10,{phase:HURT,swing});
    eq(hurt,11);
    eq(w.hit(a,v,hurt,{swing}),11);
    eq(w.hit(v,a,10,{swing}),8.5);
});

test('environment damage and delayed gaze respect dimension and tick window', w => {
    const a = w.p('m','mage'), v = w.p('v',null), other = w.p('other',null,0,null,w.level('minecraft:the_nether'));
    const hit = (target, msg) => w.hit(null,target,28,{phase:HURT,msg});
    eq(hit(v,'drown'),28);
    a.usedItemHand='MAIN_HAND';
    a.tagSet.add('pvp_dmg_staves_10');
    w.native.get('net.minecraftforge.event.entity.living.LivingEntityUseItemEvent$Finish')({
        entity:a, item:{...item('staves'),id:'thegaze:gaze_staff'}
    });
    eq(hit(v,'magic'),28);
    w.time.gameTime+=40;
    eq(hit(other,'magic'),28);
    eq(hit(v,'magic'),30.8);
    w.time.gameTime+=4;
    eq(hit(v,'magic'),28);
});

test('late support lookup failure preserves damage and guard, logs once per ten seconds and recovers', w => {
    const a=w.p('a','warrior'), v=w.p('v',null,1);
    const list=v.level.server.playerList, original=list.getPlayers;
    list.getPlayers=()=>{throw Error('support unavailable')};
    for(let i=0;i<3;i++) eq(w.hit(a,v,8),8);
    assert.equal(a.persistentData.getLong(NS+'warrior_cd'),0);
    assert.equal(a.persistentData.getLong(NS+'guard_until'),0);
    assert.equal(w.errors.length,1);
    assert.match(w.errors.shift(),/aureliaOnSignatureDamage.*support unavailable/);
    w.advance(10000);
    eq(w.hit(a,v,8),8);
    assert.match(w.errors.shift(),/suppressed=2/);
    list.getPlayers=original;
    eq(w.hit(a,v,8),8);
    eq(w.hit(v,a,10),8.5);
});

test('friendly fire covers melee and owned projectiles without canceling enemy or self damage', w => {
    const hooks=new Map();
    vm.runInNewContext(fs.readFileSync(path.join(root,'kubejs/startup_scripts/team_protection.js'),'utf8'),
        {ForgeEvents:{onEvent:(key,fn)=>hooks.set(key,fn)}});
    const a=w.p('a',null,0,'red'), ally=w.p('b',null,0,'red'), enemy=w.p('c',null,0,'blue');
    for(const p of [a,ally,enemy]) p.isAlliedTo=other=>other.team===p.team;
    function canceled(target,actual,direct) {
        let result=false;
        hooks.get('net.minecraftforge.event.entity.living.LivingAttackEvent')({
            entity:target,source:{getActual:()=>actual,getImmediate:()=>direct},setCanceled:x=>{result=x}
        });
        return result;
    }
    assert.equal(canceled(ally,a,a),true);
    assert.equal(canceled(ally,null,new Arrow(a)),true);
    assert.equal(canceled(enemy,a,a),false);
    assert.equal(canceled(a,a,a),false);
});

const magic = { msg: 'indirectMagic', explicit: 'staves' };

test('startup-only Forge hooks forward live real callbacks and native damage stages remain separate', w => {
    const a = w.p('w', 'warrior'), v = w.p('e', null, 4);
    a.tagSet.add('pvp_dmg_weapons_10_old');
    eq(w.hit(a, v, 10, { phase: HURT }), 11);
    eq(w.hit(v, a, 10), 10); // LivingHurt must not arm the signature.
    eq(w.hit(a, v, 10), 10); // Neither reapplies the historical tag bonus nor has recursion.
    eq(w.hit(v, a, 10), 8.5);
    let calls = 0;
    w.globals.aureliaOnSignatureDamage = () => { calls++; };
    w.hit(a, v, 8);
    assert.equal(calls, 1, 'bridge resolves the new realm callback without a new listener');
});

test('warrior exact 4-block reach, one guard, 1.5 HP cap, 12-second cooldown', w => {
    const a = w.p('a', 'warrior'), b = w.p('b', null, 4.01);
    w.hit(a, b, 8);
    b.x = 4; eq(w.hit(b, a, 8), 8);
    w.hit(a, b, 8); eq(w.hit(b, a, 3), 2.4); eq(w.hit(b, a, 20), 20);
    w.time.gameTime = 1239;
    w.hit(a, b, 8); eq(w.hit(b, a, 20), 20);
    w.time.gameTime = 1240;
    w.hit(a, b, 8); eq(w.hit(b, a, 20), 18.5);
});

test('warrior guard expires at 3 seconds; own actives, bow and allies cannot trigger', w => {
    const a = w.p('a', 'warrior', 0, 'a'), ally = w.p('ally', null, 1, 'a'), b = w.p('b', null, 3, 'b');
    w.hit(a, ally, 8);
    w.hit(a, b, 8, { explicit: 'weapons' });
    a.mainHandItem = item('bows'); w.hit(a, b, 8);
    eq(w.hit(b, a, 8), 8);
    a.mainHandItem = item('weapons'); w.hit(a, b, 8);
    w.time.gameTime = 1060;
    eq(w.hit(b, a, 8), 8);
});

test('mage timed echo: 4s inclusive, one damage event, 2 HP cap, then 10-second cooldown', w => {
    const a = w.p('m', 'mage'), b = w.p('b', null, 8), c = w.p('c', null, 9);
    eq(w.hit(a, b, 20, magic), 20);
    w.time.gameTime = 1079; eq(w.hit(a, b, 20, magic), 20);
    w.time.gameTime = 1080; eq(w.hit(a, c, 20, magic), 22);
    eq(w.hit(a, b, 20, magic), 20);
    w.time.gameTime = 1279; eq(w.hit(a, b, 20, magic), 20);
    w.time.gameTime = 1280; eq(w.hit(a, b, 2, magic), 2);
    w.time.gameTime = 1360; eq(w.hit(a, c, 2, magic), 2.4);
});

test('mage echo expires at exactly 10s; wrong-source magic and canceled events never charge', w => {
    const a = w.p('m', 'mage'), b = w.p('b');
    eq(w.hit(a, b, 10, { ...magic, canceled: true }), 10);
    eq(w.hit(a, b, 10, { msg: 'indirectMagic' }), 10);
    eq(w.hit(a, b, 10, { ...magic, direct: new Summon(a) }), 10);
    w.time.gameTime = 1080; eq(w.hit(a, b, 10, magic), 10);
    w.time.gameTime = 1280; eq(w.hit(a, b, 10, magic), 10);
    w.time.gameTime = 1360; eq(w.hit(a, b, 10, magic), 12);
});

test('archer uses launch XZ, even after moving or swapping items; cooldown and one piercing projectile', w => {
    const a = w.p('archer', 'archer'), b = w.p('b', null, 15.999), c = w.p('c', null, 32);
    a.mainHandItem = item('bows');
    const arrow = w.arrow(a, 'main');
    // Rejoin/replay of spawn after movement must not overwrite the launch point.
    arrow.x = 14; w.spawn(arrow);
    a.x = -50; a.mainHandItem = item('weapons');
    b.y = 50;
    eq(w.hit(a, b, 20, { direct: arrow }), 20);
    a.x = 15.9; b.x = 16;
    eq(w.hit(a, b, 20, { direct: arrow }), 21.5);
    w.time.gameTime = 1080;
    eq(w.hit(a, c, 20, { direct: arrow }), 20);
    a.mainHandItem = item('bows'); a.x = 0;
    const next = w.arrow(a, 'new');
    eq(w.hit(a, c, 4, { direct: next }), 4.6);
    const fast = w.arrow(a, 'during-cooldown');
    w.time.gameTime = 1159; eq(w.hit(a, c, 20, { direct: fast }), 20);
    w.time.gameTime = 1160; eq(w.hit(a, c, 20, { direct: fast }), 21.5);
});

test('archer requires launch unlock + bow origin + owner + category and excludes trident/actives', w => {
    const a = w.p('archer', 'archer'), b = w.p('b', null, 32), fake = w.p('f', 'archer');
    a.mainHandItem = item('weapons');
    const mislabeled = w.arrow(a, 'wrong weapon');
    a.mainHandItem = item('bows'); w.spawn(mislabeled);
    eq(w.hit(a, b, 20, { direct: mislabeled }), 20);
    const spear = new Trident(a); w.spawn(spear);
    eq(w.hit(a, b, 20, { direct: spear }), 20);
    eq(w.hit(a, b, 20, { explicit: 'bows' }), 13); // Skill ceiling, not a launch-triggered signature.
    const old = w.arrow(a, 'altered owner'); old.owner = fake;
    eq(w.hit(a, b, 20, { direct: old }), 20);
    a.unlockedSkills.delete('pvp_skills:archer:archer_signature');
    const beforeUnlock = w.arrow(a, 'before unlock');
    a.unlockedSkills.add('pvp_skills:archer:archer_signature');
    eq(w.hit(a, b, 20, { direct: beforeUnlock }), 20);
});

test('archer active 65% max health ceiling: no signature required; only categorized genuine PvP skills', w => {
    const a = w.p('a', 'archer', 0, 'red'), b = w.p('b', null, 1, 'blue');
    const m = w.p('m', 'mage', 0, 'red'), s = w.p('s', 'support', 0, 'blue');
    s.spectator = true;
    a.tagSet.delete('pvp_skill_archer_signature');
    a.unlockedSkills.delete('pvp_skills:archer:archer_signature');
    const attack = { explicit: 'bows' };
    eq(w.hit(a, b, 69.3, attack), 13);
    eq(w.hit(a, b, 12, attack), 12);
    b.maxHealth = 30;
    eq(w.hit(a, b, 69.3, attack), 19.5);
    eq(w.hit(a, b, 69.3), 69.3);
    eq(w.hit(a, b, 69.3, { ...attack, direct: new Arrow(a) }), 69.3);
    eq(w.hit(a, b, 69.3, { ...attack, direct: new Summon(a) }), 69.3);
    eq(w.hit(a, b, 69.3, { ...attack, msg: 'fall' }), 69.3);
    eq(w.hit(m, b, 69.3, attack), 69.3);
    eq(w.hit(a, new Summon(b), 69.3, attack), 69.3);
    s.spectator = false;
    eq(w.hit(a, b, 69.3, attack), 17.5); // Apply the ally's 2 HP ceiling after the active ceiling.
});

test('support: six block inclusive, nearest deterministic single shield, shared cooldown, solo cap', w => {
    const v = w.p('v', null, 0, 'blue'), a = w.p('enemy', null, 1, 'red');
    const out = w.p('ooo', 'support', 6.001, 'blue');
    eq(w.hit(a, v, 20), 20);
    const z = w.p('z', 'support', 6, 'blue'), b = w.p('b', 'support', -6, 'blue');
    eq(w.hit(a, v, 20), 18);
    eq(b.persistentData.getLong(NS + 'support_cd'), 1240);
    eq(z.persistentData.getLong(NS + 'support_cd'), 0);
    eq(out.persistentData.getLong(NS + 'support_cd'), 0);
    eq(w.hit(a, v, 20), 18); // Next hit may select another ready support, never stack on same hit.
    eq(w.hit(a, v, 20), 20);
    b.health = 10;
    eq(w.hit(a, b, 20), 20); // Helped ally on same cooldown.
    w.time.gameTime = 1240; z.x = 9;
    b.health = 10.001; eq(w.hit(a, b, 20), 20);
    b.health = 10; eq(w.hit(a, b, 5), 4.5);
    w.time.gameTime = 1480; eq(w.hit(a, b, 20), 19);
});

test('guard and support compose sequentially with explicit ceilings, no duplicated armor pass', w => {
    const a = w.p('w', 'warrior', 0, 'w'), b = w.p('b', null, 2, 'b');
    const s = w.p('s', 'support', 3, 'w');
    w.hit(a, b, 7);
    eq(w.hit(b, a, 7), 4.48); // 7 * .8 guard then * .8 cover.
    eq(s.persistentData.getLong(NS + 'support_cd'), 1240);
    eq(w.hit(b, a, 7), 7);
});

test('non-players, storm, same team, own hits, friendly summon, cross-dimension and invalid values', w => {
    const s = w.p('s', 'support', 0, 'team'), b = w.p('b', null, 1, 'team'), e = w.p('e', null, 2, 'enemy');
    eq(w.hit(null, b, 20, { msg: 'outOfWorld' }), 20);
    eq(w.hit(b, b, 20), 20);
    eq(w.hit(s, b, 20), 20);
    eq(w.hit(s, b, 20, { direct: new Summon(s) }), 20);
    eq(w.hit(new Summon(e), b, 20), 20);
    eq(w.hit(e, b, 20, { direct: new Summon(e) }), 20);
    e.level = w.level('minecraft:the_nether'); eq(w.hit(e, b, 20), 20);
    e.level = b.level; eq(w.hit(e, b, Infinity), Infinity);
    eq(w.hit(e, b, 0), 0); eq(w.hit(e, b, -1), -1);
    assert.ok(Number.isNaN(w.hit(e, b, NaN)));
    eq(w.hit(e, b, 20, { canceled: true }), 20);
    e.spectator = true; eq(w.hit(e, b, 20), 20);
    e.spectator = false; e.creative = true; eq(w.hit(e, b, 20), 20);
    e.creative = false; assert.equal(s.persistentData.getLong(NS + 'support_cd'), 0);
    eq(w.hit(e, b, 20), 18);
});

test('skill and exclusive class checks: tags alone, stale nodes, locked category/root cannot confer power', w => {
    const a = w.p('m', 'mage'), b = w.p('v');
    a.tagSet.add('pvp_class_warrior'); w.hit(a, b, 10, magic);
    a.tagSet.delete('pvp_class_warrior');
    a.unlockedSkills.delete('pvp_skills:mage:root_mage'); w.hit(a, b, 10, magic);
    a.unlockedSkills.add('pvp_skills:mage:root_mage');
    a.unlockedCategories.delete('pvp_skills:mage'); w.hit(a, b, 10, magic);
    a.unlockedCategories.add('pvp_skills:mage');
    a.unlockedSkills.delete('pvp_skills:mage:mage_signature'); w.hit(a, b, 10, magic);
    a.unlockedSkills.add('pvp_skills:mage:mage_signature');
    eq(a.persistentData.getLong(NS + 'echo_end'), 0);
    w.hit(a, b, 10, magic); w.time.gameTime = 1080; eq(w.hit(a, b, 10, magic), 12);
});

test('lifecycle: dimension/relog kill windows and arrow token, preserve cooldown; death/reset clears all', w => {
    const m = w.p('m', 'mage'), a = w.p('a', 'archer'), b = w.p('b', null, 32);
    a.mainHandItem = item('bows');
    const old = w.arrow(a, 'old'), spare = w.arrow(a, 'spare');
    eq(w.hit(a, b, 20, { direct: old }), 21.5);
    w.hit(m, b, 20, magic);
    w.dimension(m);
    eq(m.persistentData.getLong(NS + 'echo_end'), 0);
    w.logout(a); w.login(a);
    eq(a.persistentData.getLong(NS + 'archer_cd'), 1080);
    w.time.gameTime = 1080; eq(w.hit(a, b, 20, { direct: spare }), 20);
    const next = w.arrow(a, 'fresh');
    eq(w.hit(a, b, 20, { direct: next }), 21.5);
    w.globals.aureliaResetSignatures(a, true);
    eq(a.persistentData.getLong(NS + 'archer_cd'), 0);
    eq(w.hit(a, b, 20, { direct: w.arrow(a, 'post-reset') }), 21.5);
});
test('real class lock, death and respawn handlers revoke open windows, tags and cooldowns', w => {
    w.loadClassReset();
    const m = w.p('m', 'mage'), v = w.p('v', null, 5);
    w.hit(m, v, 20, magic);
    assert.equal(m.persistentData.getLong(NS + 'echo_end'), 1200);
    w.lock(m, 'mage', 'mage_signature');
    assert.equal(m.persistentData.getLong(NS + 'echo_end'), 0);
    m.unlockedSkills.add('pvp_skills:mage:mage_signature');
    w.hit(m, v, 20, magic);
    w.time.gameTime = 1080;
    eq(w.hit(m, v, 20, magic), 22);
    w.respawn(m, true);
    assert.equal(m.persistentData.getLong(NS + 'mage_cd'), 1280);
    w.death(m);
    assert.equal(m.persistentData.getLong(NS + 'mage_cd'), 0);
    assert.equal(m.tagSet.has('pvp_class_mage'), false);
    assert.equal(m.tagSet.has('pvp_skill_mage_signature'), false);
    w.respawn(m);
    assert.equal(m.unlockedSkills.size, 0);
    assert.equal(m.unlockedCategories.size, 4);
});
console.log('All signature + startup bridge tests passed. Forge/Rhino and game registration remain a manual integration check.');

