// Class signatures. Server-side PvP only. 20 game ticks = one second.
// Inputs are positive LivingDamageEvent health damage (after vanilla armor/absorption);
// no new hurt() call, effect, damage source, persistent attribute, or absorption hearts.
(function () {
    var SP = Java.loadClass('net.minecraft.server.level.ServerPlayer');
    var Arrow = Java.loadClass('net.minecraft.world.entity.projectile.AbstractArrow');
    var Trident = Java.loadClass('net.minecraft.world.entity.projectile.ThrownTrident');
    var JavaProjectile=Java.loadClass('net.minecraft.world.entity.projectile.Projectile');
    var Combat = Java.loadClass('pvp.classskills.core.PvpCombatUtil');
    var JUUID = Java.loadClass('java.util.UUID');
    var roles = ['warrior', 'mage', 'archer', 'support'];
    var ns = 'aurelia_sig1_';
    var windows = ['guard_until','echo_open','echo_end','arrow_token'];
    var cooldowns = ['warrior_cd','mage_cd','archer_cd','support_cd'];
    var range2 = function (a,b) {
        var x = Number(a.x)-Number(b.x), y = Number(a.y)-Number(b.y), z = Number(a.z)-Number(b.z);
        return x*x + y*y + z*z;
    };
    function read(p,k) { return Number(p.persistentData.getLong(ns+k)); }
    function set(p,k,v) { p.persistentData.putLong(ns+k,v); }
    function tick(p) { return Number(p.level.server.getOverworld().getTime()); }
    function ok(p) {
        return p instanceof SP && !p.level.isClientSide() && p.isAlive() && !p.isSpectator() && !p.isCreative();
    }
    function role(p,id) {
        if (!ok(p) || !p.tags.contains('pvp_class_'+id)) return false;
        for (var i=0;i<roles.length;i++) if (roles[i] !== id && p.tags.contains('pvp_class_'+roles[i])) return false;
        var cat='pvp_skills:'+id;
        return PufferfishSkills.isCategoryUnlocked(p,cat) && PufferfishSkills.isSkillUnlocked(p,cat,'root_'+id);
    }
    function owns(p,id) {
        return p.tags.contains('pvp_skill_'+id+'_signature') && role(p,id) &&
            PufferfishSkills.isSkillUnlocked(p,'pvp_skills:'+id,id+'_signature');
    }
    function reset(p,full) {
        if (!p || !(p instanceof SP)) return;
        var d=p.persistentData;
        for (var i=0;i<windows.length;i++) d.remove(ns+windows[i]);
        if (full) for (var j=0;j<cooldowns.length;j++) d.remove(ns+cooldowns[j]);
    }
    // On ordinary relog/dimension change invalidate opened windows and in-flight arrows.
    // Keep the cooldown timestamps so a quick relog is never a free proc.
    global.aureliaResetSignatures = reset;
    PlayerEvents.loggedIn(function(e){reset(e.player,false);});
    PlayerEvents.loggedOut(function(e){reset(e.player,false);});
    global.aureliaSignatureDimension = function(e){reset(e.entity,false);};

    // Authoritative launch snapshot; hit-time hand and player location never determine distance.
    global.aureliaSignatureArrow = function (arrow,owner,cat) {
        if (!(arrow instanceof Arrow) || arrow instanceof Trident) return;
        var d=arrow.persistentData;
        if (d.contains(ns+'seen')) return;
        d.putBoolean(ns+'seen',true);
        if (cat!=='bows' || !ok(owner) || !owns(owner,'archer')) return;
        var od=owner.persistentData;
        var token=String(od.getString(ns+'arrow_token'));
        if (!token) {token=String(JUUID.randomUUID()); od.putString(ns+'arrow_token',token);}
        d.putString(ns+'token', token);
        d.putString(ns+'owner', String(owner.uuid));
        d.putDouble(ns+'x',Number(arrow.x)); d.putDouble(ns+'z',Number(arrow.z));
    };

    function qualifiesArrow(a,arrow,t) {
        if (!(arrow instanceof Arrow) || arrow instanceof Trident) return false;
        var d=arrow.persistentData;
        if (d.getBoolean(ns+'spent') || !d.contains(ns+'token')) return false;
        if (String(d.getString(ns+'owner')) !== String(a.uuid) ||
            String(d.getString(ns+'token')) !== String(a.persistentData.getString(ns+'arrow_token'))) return false;
        var o=arrow.getOwner();
        if (!o || String(o.uuid)!==String(a.uuid)) return false;
        var dx=Number(t.x)-Number(d.getDouble(ns+'x')), dz=Number(t.z)-Number(d.getDouble(ns+'z'));
        return dx*dx+dz*dz >= 256;
    }
    function melee(a,t,src) {
        var direct=src.getImmediate();
        // Only a normal player melee attack. Explicitly categorized actives may fake playerAttack.
        if (!(direct instanceof SP) || String(direct.uuid)!==String(a.uuid) ||
            String(src.getType())!=='player' || a.persistentData.contains('pvp_skill_damage_cat') || range2(a,t)>16) return false;
        // Epic Fight exposes the actual swing item; never count a projectile or staff hit as a sword.
        var stack = typeof src.getUsedItem==='function' ? src.getUsedItem() : a.mainHandItem;
        return stack && !stack.isEmpty() && stack.hasTag('pvp_skills:weapons');
    }
    function pickSupport(victim,attacker,now) {
        // Nearby eligible ally first; deterministic UUID tie-break; no planet-wide stacking.
        var all=victim.level.server.playerList.getPlayers(), best=null, bestD=37, bestId='';
        for(var i=0;i<all.size();i++) {
            var p=all.get(i);
            if(!ok(p) || String(p.uuid)===String(victim.uuid) ||
               String(p.level.dimension)!==String(victim.level.dimension)) continue;
            var d=range2(p,victim);
            if(d>36 || !owns(p,'support') || read(p,'support_cd')>now ||
               !Combat.areAllies(p,victim) || Combat.areAllies(p,attacker)) continue;
            var key=String(p.uuid);
            if(d<bestD || (d===bestD && key<bestId)){best=p;bestD=d;bestId=key;}
        }
        if(best) return {player:best, rate:0.20, cap:2};
        if(Number(victim.getHealth())<=Number(victim.getMaxHealth())/2 &&
            owns(victim,'support') && read(victim,'support_cd')<=now)
            return {player:victim,rate:0.10,cap:1};
        return null;
    }

    global.aureliaOnSignatureDamage = function (event) {
        if(!event || event.isCanceled()) return;
        var amount=Number(event.amount);
        if(!(amount>0) || !isFinite(amount)) return;
        var v=event.entity, src=event.source;
        if(!ok(v) || !src) return;
        var a=src.getActual(), direct=src.getImmediate();
        // Never infer PvP from main-hand/nearby players. Summons, self, teammates and storm excluded.
        if(!ok(a) || !direct || (direct!==a && String(direct.uuid)!==String(a.uuid) &&
            !(direct instanceof Arrow) && !(direct instanceof JavaProjectile)) ||
            String(a.uuid)===String(v.uuid) || Combat.areAllies(a,v) ||
            String(a.level.dimension)!==String(v.level.dimension)) return;
        var now=tick(v), n=amount, close=melee(a,v,src);

        // Defer cooldown and token writes until eligibility and damage calculations succeed.
        var updates=[], spendArrow=false;
        function queue(player,key,value) { updates.push([player,key,value]); }
        // ClassSkillRegistry delivers penetrating snipe (and its weaker bow-tagged trap/rain)
        // synchronously as playerAttack(caster). Vanilla/projectile/PvE paths are untouched.
        if (String(direct.uuid)===String(a.uuid) && String(src.getType())==='player' &&
            String(a.persistentData.getString('pvp_skill_damage_cat'))==='bows' && role(a,'archer')) {
            n=Math.min(n,Number(v.getMaxHealth())*0.65);
        }
        if(close && owns(a,'warrior') && read(a,'warrior_cd')<=now) {
            queue(a,'guard_until',now+60); queue(a,'warrior_cd',now+240);
        }
        var spell=String(src.getType());
        if((spell==='magic' || spell==='indirectMagic') && String(direct.uuid)===String(a.uuid) &&
           String(a.persistentData.getString('pvp_skill_damage_cat'))==='staves' && owns(a,'mage') && read(a,'mage_cd')<=now) {
            var end=read(a,'echo_end'), open=read(a,'echo_open');
            if(end>now && now>=open) {
                n+=Math.min(2,n*0.20);
                queue(a,'echo_open',0); queue(a,'echo_end',0); queue(a,'mage_cd',now+200);
            } else if(end<=now) {
                queue(a,'echo_open',now+80); queue(a,'echo_end',now+200);
            }
        }
        if(qualifiesArrow(a,direct,v) && owns(a,'archer') && read(a,'archer_cd')<=now) {
            n+=Math.min(1.5,n*0.15);
            queue(a,'archer_cd',now+80); spendArrow=true;
        }
        if(close && owns(v,'warrior') && read(v,'guard_until')>now) {
            n-=Math.min(1.5,n*0.20); queue(v,'guard_until',0);
        }
        var cover=pickSupport(v,a,now);
        if(cover) {
            n-=Math.min(cover.cap,n*cover.rate); queue(cover.player,'support_cd',now+240);
        }
        if(!isFinite(n)) throw new Error('Invalid signature damage');
        if(n!==amount) event.setAmount(n);
        for(var i=0;i<updates.length;i++) set(updates[i][0],updates[i][1],updates[i][2]);
        if(spendArrow) direct.persistentData.putBoolean(ns+'spent',true);
    };
})();
