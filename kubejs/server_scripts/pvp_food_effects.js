// 巧克力与滚木辣条食用后附加 5 秒抗性提升 III（minecraft:resistance, 100 ticks, amplifier 2）
const RESISTANCE_SNACKS = [
  'joker:chocolate',
  'spiderman:latiao'
];

RESISTANCE_SNACKS.forEach(itemId => {
  ItemEvents.foodEaten(itemId, event => {
    const entity = event.entity;
    if (!entity || !entity.potionEffects) return;
    // duration: 100 ticks (5s), amplifier: 2 (Resistance III), ambient: false, showParticles: true
    entity.potionEffects.add('minecraft:resistance', 100, 2, false, true);
  });
});
