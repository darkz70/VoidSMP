package me.darkz70.quirks.boss;

import me.darkz70.quirks.VoidQuirksPlugin;

/** Одна именованная способность босса: применяется к активному фаиту. */
@FunctionalInterface
public interface BossAbility {

    void run(VoidQuirksPlugin plugin, BossFight fight);
}
