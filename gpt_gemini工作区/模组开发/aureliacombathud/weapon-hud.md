# Weapon HUD bridge audit

Only read-only foreign caches, native resource locations and native `KeyMapping` objects are used. A foreign class/field/API mismatch, missing icon, or unknown state must retain its original HUD. No mechanics, network, or original jars are modified. The three-slot model uses the mod's existing Z/X/C defaults solely as a layout convention, never as a hardcoded replacement binding.

| installed mod | source of authority | native overlay ID | handling |
| --- | --- | --- | --- |
| guandao 1.3.0 | pvp.guandao.Saber.holding(Player), client.Client KEYS/ICONS, cds/total, stacks/follow/charge from Net.Hud | guandao:guandao_skills | read cooldowns and stacking, follow-up and charge; X follow-up ready even when base CD ticking |
| excalibur 1.3.0 | pvp.excalibur.Saber.holding, client.Client KEYS/ICONS, cds/total Net.Hud; charging and chargeTicks | excalibur:saber_skills | ordinary phases replaceable; while charging keep native center charge meter & detail |
| eastaff 2.0.1 | pvp.eastaff.Ea.holding, client.Client KEYS/ICONS, cds/total | eastaff:ea_skills | three actual cooldowns |
| crescentbow 3.0.0 | pvp.crescentbow.BowHand.active, CrescentKeys.KEYS, CrescentHud.ICONS/skillRem/skillTotal, hoverRem/fanRem | crescentbow:crescentbow_hud | ordinary phases replaceable; original retained while drawing, hovering or hit-feedback active |
| lumenstaff 1.3.0 | pvp.lumenstaff.StaffHand.active, StaffKeys.KEYS, StaffHud.ICONS/remaining/total | lumenstaff:piercer_skills | native timers |
| starbolt 1.0.0 | pvp.starbolt.CrossbowHand.active, StarboltKeys.KEYS, StarboltHud.ICONS/skillRem/skillTotal, ammo/maxAmmo/rechargeRem/heavyRem/overdriveRem | starbolt:starbolt_hud | includes real ammo + recharge/overdrive information, the active overdrive does not falsely mark C as ready |
| alexweapon 1.0.0 | com.alexweapon.client.ClientSkillState, ModKeyBindings SKILL_1–3, AlexHudOverlay.SKILL_ICONS | alexweapon:alexweapon_skills | native overlay stays while spirit or refresh flash active |
| swordmagic 1.4.0 | swordmagic.client.Client.held(), dynamic Loadout.at(), IWeaponSkill.id/icon/name, timers/clock, Flair.hits/life | swordmagic:skills | actual weapon-specific loadout (not a fixed icon set), retain native if any slot unknown |
| captainamerica 1.0.0 | pvp.captainamerica.client.ShieldKeys.usable(), KEYS/ICONS/CLIENT_CD/COOLDOWN_SECONDS | captainamerica:captainamerica_shield_hud | weapon-shield Z/X/C only; transformation V/B/R handled separately |

Audit scope: types and sources above are installed/checked out as of this pass. Reflection method accesses only client caches; a mismatch is conservative. Unknown/unsupported weapons including single-action arcanegrapple/thegaze or guns are not falsely given three ready Z/X/C slots. The native overlays are registered with Forge and cancelable by exact ResourceLocation ID; no renderer Mixin necessary. Auxiliary native HUD retention is intentional. QA (compile, live weapon/cooldown switch, icon sizing, GUI scaling) is owned by the parent integration task and not claimed complete here.

Read actual IHDR sizes from installed JARs: guandao/crescentbow 20×20; Excalibur, Ea, Alex, Swordmagic and Captain America 32×32; Lumenstaff and Starbolt 48×48. The slot carries these as Atlas(0,0,size,size,size,size), ensuring the full original icon renders.
