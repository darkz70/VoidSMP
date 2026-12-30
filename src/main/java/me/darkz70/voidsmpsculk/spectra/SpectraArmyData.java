package me.darkz70.voidsmpsculk.spectra;

import me.darkz70.voidsmpsculk.spectra.entity.SpectraSoldierEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Состояние армии одного владельца. Часть полей — персистентные (сериализуются в JSON),
 * часть — transient runtime (РТС-сессия, ссылки на сущности — не сохраняются).
 */
public final class SpectraArmyData {

    // ---------- персистентные ----------
    public UUID owner = UUID.randomUUID();
    public List<SoldierData> soldiers = new ArrayList<>();
    public List<RegimentData> regiments = new ArrayList<>();
    public int nextSoldierId = 1;
    public int nextRegimentId = 1;

    public long legionReadyAt = 0L;          // когда можно снова призвать легион
    public long totemReadyAt = 0L;           // когда снова сработает тотем
    public long generalRespawnAt = -1L;      // -1 = генерал жив/не мёртв, иначе момент возрождения

    public BaseData base = null;             // точка базы для тотемного респавна

    // ---------- runtime (не сохраняется) ----------
    public boolean rtsActive = false;
    public int rtsMode = SpectraConfig.MODE_ATTACK;
    public int rtsTargetEntityId = -1;       // цель армии в РТС (-1 = нет)
    public transient int escortEntityId = -1; // сопровождаемый кликом свой юнит в РТС (-1 = нет)
    public Vec3 retreatPoint = null;         // точка скручивания (по умолчанию — позиция владельца)
    public Vec3 rtsAnchor = null;            // где стоит тело владельца во время РТС
    public transient Vec3 rtsReturn = null;  // точка возврата тела при выходе из РТС (якорь)
    public long lastOrderAt = 0L;            // последний приказ (для правила «10с -> скручивание»)
    public boolean wasSneaking = false;
    public long shiftWindowStart = 0L;
    public int shiftToggles = 0;
    public transient SpectraSoldierEntity ownerBody = null; // НПЦ-тело владельца в РТС (не сохраняется)
    public int rtsPanX = 0; // запрошенный клиентом пан камеры от якоря (блоки, сервер двигает тело туда)
    public int rtsPanZ = 0;
    public double rtsCamY = 0; // плавная высота тела-камеры над паном (RON сглаживает Y)
    public boolean rtsDeathLink = false; // true только в момент смертельного linked-урона от смерти копии

    public static final class SoldierData {
        public int id;
        public boolean general = false;
        public int tier = SpectraConfig.TIER_NONE;
        public int regimentId = -1;          // -1 = не в полку; генерал всегда отдельно
        public String name = "";             // ник бойца (пусто = без ника)
        public transient net.minecraft.world.phys.Vec3 microGoal = null;   // микро-приказ РТС: точка
        public transient Integer microTargetId = null;                      // микро-приказ РТС: цель
        public transient boolean microAttackMove = false;                   // attack-move к точке (RON)
        public transient SpectraSoldierEntity entity; // живая сущность, не сохраняется

        public SoldierData() {}

        public SoldierData(int id, boolean general) {
            this.id = id;
            this.general = general;
        }
    }

    public static final class RegimentData {
        public int id;
        public String name = "Полк";
        public boolean enabled = true;
        public boolean locked = false;       // зарезервировано: генерал нельзя отключить

        public RegimentData() {}

        public RegimentData(int id, String name) {
            this.id = id;
            this.name = name;
        }

        public int memberCount(SpectraArmyData army) {
            int n = 0;
            for (SoldierData s : army.soldiers) if (!s.general && s.regimentId == id) n++;
            return n;
        }
    }

    public static final class BaseData {
        public String dimension = "minecraft:overworld";
        public double x, y, z;

        public BaseData() {}

        public BaseData(String dimension, double x, double y, double z) {
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public Vec3 toVec3() {
            return new Vec3(x, y, z);
        }
    }

    // ---------- удобные геттеры ----------

    public boolean generalAlive() {
        return generalRespawnAt < 0L;
    }

    public SoldierData general() {
        for (SoldierData s : soldiers) if (s.general) return s;
        return null;
    }

    public SoldierData soldierById(int id) {
        for (SoldierData s : soldiers) if (s.id == id) return s;
        return null;
    }

    public RegimentData regimentById(int id) {
        for (RegimentData r : regiments) if (r.id == id) return r;
        return null;
    }

    /** Бойцы-солдаты без генерала. Лимит 35 по ТЗ считаем только по солдатам;
     *  генерал — отдельная постоянная единица. */
    public int soldierCount() {
        int n = 0;
        for (SoldierData s : soldiers) if (!s.general) n++;
        return n;
    }
}
