package me.darkz70.voidsmpsculk.spectra.network;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO снимка армии для клиентских экранов. Собирается на сервере, уходит одним пакетом.
 */
public final class SpectraSnapshot {

    public boolean openMain = false;      // true = открыть главное меню (нажата G)
    public int soldierCount = 0;
    public int maxSoldiers = 35;
    public boolean generalAlive = true;
    public long generalRespawnRemainingMs = 0L;
    public long legionCdRemainingMs = 0L;
    public long totemCdRemainingMs = 0L;
    public boolean rtsActive = false;
    public int rtsMode = 0;
    public int rtsTargetEntityId = -1; // подсвеченная цель в РТС (entity id, -1 = нет)
    public int escortEntityId = -1;    // сопровождаемый кликом юнит в РТС (-1 = нет)
    public boolean hasBase = false;

    public List<RegimentView> regiments = new ArrayList<>();
    public List<SoldierView> soldiers = new ArrayList<>();

    public static final class RegimentView {
        public int id;
        public String name = "";
        public boolean enabled = true;
        public boolean locked = false;
        public int count = 0;
    }

    public static final class SoldierView {
        public int id;
        public boolean general = false;
        public int tier = 0;
        public int regimentId = -1;
        public boolean deployed = false; // живая сущность существует
        public String name = "";
    }
}
