package me.darkz70.quirks.arcana;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Таблица заклинаний Arcana: КАЖДАЯ из 12 стихий получает одинаковый по
 * размеру набор из <b>30</b> заклинаний (как у Лёши в заявке — «в каждой
 * аркане должно быть 30 разных заклинаний», новое заклинание примерно каждые
 * 2 уровня):
 *
 * <ul>
 *   <li>Уровни 1-8, 20 (9 слотов) — исходный костяк Арканы: удар/щит/рывок
 *   ({@link ArcanaBasics}), два бафа-способности, три «блочных» воздействия и
 *   ультимейт ({@link ArcanaUltimates}) — без изменений, см. задачу #99.</li>
 *   <li>21 дополнительный слот (уровни 9, 11, 13 ... 49) — заклинания,
 *   «портированные» из СТАРОЙ 6-стихийной магии (Огонь/Вода/Ветер/Земля/Свет —
 *   Тьма не бралась за основу) плюс новые заклинания с геометрическими
 *   партикл-узорами ({@link ArcanaGeo}), выполняются через
 *   {@link ArcanaPorted}. Раскладка по уровням НЕ одинакова для всех стихий:
 *   «родная» для заклинания стихия получает его раньше (дёшево), остальные —
 *   позже (дорого) — например, Вихрь (бывшая способность Ветра) у Ветра
 *   открывается рано, а у Камня — ближе к концу прогрессии.</li>
 * </ul>
 */
final class ArcanaSpells {

    private ArcanaSpells() {}

    /** Группа старой системы, из которой «портировано» заклинание (NONE — новое, без старого аналога). */
    private enum OldGroup { FIRE, WATER, WIND, EARTH, LIGHT, NONE }

    /** «Родная» группа каждой из 12 стихий Арканы — определяет, кому заклинание достаётся дёшево. */
    private static final Map<Arcana, OldGroup> NATIVE = new EnumMap<>(Arcana.class);
    static {
        NATIVE.put(Arcana.FIRE, OldGroup.FIRE);
        NATIVE.put(Arcana.WATER, OldGroup.WATER);
        NATIVE.put(Arcana.ICE, OldGroup.WATER);
        NATIVE.put(Arcana.WIND, OldGroup.WIND);
        NATIVE.put(Arcana.EARTH, OldGroup.EARTH);
        NATIVE.put(Arcana.STONE, OldGroup.EARTH);
        NATIVE.put(Arcana.LIGHT, OldGroup.LIGHT);
        NATIVE.put(Arcana.BLOOD, OldGroup.NONE);
        NATIVE.put(Arcana.SOUL, OldGroup.NONE);
        NATIVE.put(Arcana.PLANTS, OldGroup.NONE);
        NATIVE.put(Arcana.ANIMALS, OldGroup.NONE);
        NATIVE.put(Arcana.DARK, OldGroup.NONE);
    }

    /** Один шаблон «портированного»/геометрического заклинания — общий для всех 12 стихий. */
    private record Template(String idSuffix, String noun, OldGroup group, ArcanaEffect effect) {}

    private static final List<Template> TEMPLATES = List.of(
            // ---- Огонь (5) ----
            new Template("boom", "взрыв", OldGroup.FIRE,
                    (sys, p, el, lvl) -> ArcanaPorted.bigBoom(p, el, lvl)),
            new Template("aura", "ореол", OldGroup.FIRE,
                    (sys, p, el, lvl) -> ArcanaPorted.elementalAura(sys.plugin(), p, el, lvl)),
            new Template("resist", "резист", OldGroup.FIRE,
                    (sys, p, el, lvl) -> ArcanaPorted.elementalResist(p, el, lvl)),
            new Template("mastery", "профи", OldGroup.FIRE,
                    (sys, p, el, lvl) -> ArcanaPorted.dualMastery(p, el, lvl)),
            new Template("guardians", "страж", OldGroup.FIRE,
                    (sys, p, el, lvl) -> ArcanaPorted.elementalGuardians(sys.plugin(), p, el, lvl)),
            // ---- Вода (3) ----
            new Template("surge", "вал", OldGroup.WATER,
                    (sys, p, el, lvl) -> ArcanaPorted.knockbackWave(p, el, lvl)),
            new Template("palisade", "частокол", OldGroup.WATER,
                    (sys, p, el, lvl) -> ArcanaPorted.twinSpikes(sys.plugin(), p, el, lvl)),
            new Template("wellspring", "родник", OldGroup.WATER,
                    (sys, p, el, lvl) -> ArcanaPorted.aoeHeal(p, el, lvl)),
            // ---- Ветер (2) ----
            new Template("vortex", "вихрь", OldGroup.WIND,
                    (sys, p, el, lvl) -> ArcanaPorted.vortexRoot(p, el, lvl)),
            new Template("leap", "прыжок", OldGroup.WIND,
                    (sys, p, el, lvl) -> ArcanaPorted.stormLeap(p, el, lvl)),
            // ---- Земля (2) ----
            new Template("fist", "кулак", OldGroup.EARTH,
                    (sys, p, el, lvl) -> ArcanaPorted.earthFist(p, el, lvl)),
            new Template("bastion", "оплот", OldGroup.EARTH,
                    (sys, p, el, lvl) -> ArcanaPorted.buildWall(sys.plugin(), p, el, lvl)),
            // ---- Свет (2) ----
            new Template("barrier", "заслон", OldGroup.LIGHT,
                    (sys, p, el, lvl) -> ArcanaPorted.shieldPool(p, el, lvl)),
            new Template("judgement", "суд", OldGroup.LIGHT,
                    (sys, p, el, lvl) -> ArcanaPorted.smiteBurst(p, el, lvl)),
            // ---- новые, геометрические (7, без родной стихии) ----
            new Template("coil", "виток", OldGroup.NONE,
                    (sys, p, el, lvl) -> ArcanaPorted.spiralBurst(p, el, lvl)),
            new Template("starfall", "звездопад", OldGroup.NONE,
                    (sys, p, el, lvl) -> ArcanaPorted.starNova(p, el, lvl)),
            new Template("pulse", "пульс", OldGroup.NONE,
                    (sys, p, el, lvl) -> ArcanaPorted.ringPulse(p, el, lvl)),
            new Template("shroud", "покров", OldGroup.NONE,
                    (sys, p, el, lvl) -> ArcanaPorted.orbitShield(p, el, lvl)),
            new Template("meteor", "метеор", OldGroup.NONE,
                    (sys, p, el, lvl) -> ArcanaPorted.meteorDrop(p, el, lvl)),
            new Template("landslide", "обвал", OldGroup.NONE,
                    (sys, p, el, lvl) -> ArcanaPorted.groundSlam(p, el, lvl)),
            new Template("chain", "разряд", OldGroup.NONE,
                    (sys, p, el, lvl) -> ArcanaPorted.chainBolt(p, el, lvl))
    );

    private static final Map<Arcana, ArcanaSpell[]> CACHE = new EnumMap<>(Arcana.class);
    static {
        for (Arcana e : Arcana.values()) {
            CACHE.put(e, build(e));
        }
    }

    static ArcanaSpell[] of(Arcana e) {
        return CACHE.get(e);
    }

    private static ArcanaSpell[] build(Arcana e) {
        String adj = e.adjective();
        List<ArcanaSpell> list = new ArrayList<>();
        // L1 — боевое
        list.add(new ArcanaSpell(e.id() + ":bolt", adj + " удар", ArcanaSpellKind.COMBAT, 1, 8, 2.5,
                (sys, p, el, lvl) -> ArcanaBasics.castL1(sys.plugin(), p, el, lvl, 3 + lvl * 0.4, 20)));
        // L2-3 — защитные
        list.add(new ArcanaSpell(e.id() + ":shield", adj + " щит", ArcanaSpellKind.DEFENSE, 2, 14, 16,
                (sys, p, el, lvl) -> ArcanaBasics.castL2(sys.plugin(), p, el, 6 + lvl / 2, Math.min(3, 1 + lvl / 6))));
        list.add(new ArcanaSpell(e.id() + ":dash", adj + " рывок", ArcanaSpellKind.DEFENSE, 3, 10, 10,
                (sys, p, el, lvl) -> ArcanaBasics.castL3(sys.plugin(), p, el, 1.3 + lvl * 0.03)));
        // L4-5 — временные способности
        list.add(new ArcanaSpell(e.id() + ":blessing", "Благословение " + adj.toLowerCase(), ArcanaSpellKind.ABILITY, 4, 16, 20,
                (sys, p, el, lvl) -> ArcanaEffects.buff(p, el, el.buffA(), 12 + lvl / 2, Math.min(2, lvl / 8))));
        list.add(new ArcanaSpell(e.id() + ":gift", "Дар " + adj.toLowerCase(), ArcanaSpellKind.ABILITY, 5, 16, 20,
                (sys, p, el, lvl) -> ArcanaEffects.buff(p, el, el.buffB(), 12 + lvl / 2, Math.min(2, lvl / 8))));
        // L6-8 — воздействие на блоки/территорию
        list.add(new ArcanaSpell(e.id() + ":touch", "Прикосновение " + adj.toLowerCase(), ArcanaSpellKind.BLOCK, 6, 18, 12,
                (sys, p, el, lvl) -> ArcanaBlockFx.touch(sys.plugin(), p, el)));
        list.add(new ArcanaSpell(e.id() + ":wave", "Волна " + adj.toLowerCase(), ArcanaSpellKind.BLOCK, 7, 24, 18,
                (sys, p, el, lvl) -> ArcanaBlockFx.wave(sys.plugin(), p, el)));
        list.add(new ArcanaSpell(e.id() + ":will", "Воля " + adj.toLowerCase(), ArcanaSpellKind.BLOCK, 8, 32, 26,
                (sys, p, el, lvl) -> ArcanaBlockFx.will(sys.plugin(), p, el)));
        // L20 — уникальное мощное заклинание, открывает доступ ко 2-й стихии
        list.add(new ArcanaSpell(e.id() + ":ultimate", "Апогей: " + e.display(), ArcanaSpellKind.ULTIMATE, 20, 60, 90,
                (sys, p, el, lvl) -> ArcanaUltimates.cast(sys.plugin(), p, el)));

        // 21 портированных/геометрических — раскладка по уровням зависит от «родства» стихии
        OldGroup primary = NATIVE.getOrDefault(e, OldGroup.NONE);
        List<Template> ordered = new ArrayList<>(TEMPLATES);
        ordered.sort(Comparator.comparingInt(t -> rank(t, primary)));
        int level = 9;
        for (Template t : ordered) {
            double mana = 20 + level * 2.2;
            double cooldown = 20 + level * 4.0;
            list.add(new ArcanaSpell(e.id() + ":" + t.idSuffix(), adj + " " + t.noun(),
                    t.group() == OldGroup.NONE ? ArcanaSpellKind.GEO : ArcanaSpellKind.PORTED,
                    level, mana, cooldown, t.effect()));
            level += 2;
        }
        return list.toArray(new ArcanaSpell[0]);
    }

    /** 0 — родная группа стихии (дёшево), 1 — универсальное (без родства), 2 — чужое (дорого). */
    private static int rank(Template t, OldGroup primary) {
        if (t.group() == OldGroup.NONE) return 1;
        if (t.group() == primary) return 0;
        return 2;
    }
}
