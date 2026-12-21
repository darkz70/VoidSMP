package me.darkz70.quirks.arcana;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

/**
 * Геометрические партикл-узоры для «порт-заклинаний» ({@link ArcanaPorted}) —
 * спираль, звезда, растущие кольца, орбита, нисходящая колонна, крест. Чисто
 * визуальные хелперы: сами по себе урона/эффектов не наносят, используются
 * поверх боевой логики для «красивого каста».
 */
final class ArcanaGeo {

    private ArcanaGeo() {}

    private static void dot(Player viewer, Arcana element, Location at) {
        if (element.color() != null) {
            viewer.getWorld().spawnParticle(Particle.DUST, at, 1, 0, 0, 0, 0,
                    new Particle.DustOptions(element.color(), 1.1f));
        } else {
            viewer.getWorld().spawnParticle(element.particle(), at, 1, 0, 0, 0, 0);
        }
    }

    /** Спираль частиц, поднимающаяся вокруг кастера. */
    static void spiralUp(Player caster, Arcana element, double radius, double height, int turns) {
        Location base = caster.getLocation();
        int steps = 40;
        for (int i = 0; i < steps; i++) {
            double t = (double) i / steps;
            double angle = t * Math.PI * 2 * turns;
            double y = t * height;
            Location p = base.clone().add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
            dot(caster, element, p);
        }
    }

    /** Звезда (n лучей) в плоскости земли вокруг кастера. */
    static void starBurst(Player caster, Arcana element, double radius, int points) {
        Location c = caster.getLocation().add(0, 0.1, 0);
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2 * i / points;
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            for (double d = 0; d <= radius; d += 0.4) {
                dot(caster, element, c.clone().add(dx * d, 0, dz * d));
            }
        }
    }

    /** Несколько растущих колец от кастера наружу. */
    static void ringPulseGrow(Player caster, Arcana element, int rings, double maxRadius) {
        Location c = caster.getLocation();
        for (int r = 1; r <= rings; r++) {
            double radius = maxRadius * r / rings;
            int points = 10 + r * 6;
            for (int i = 0; i < points; i++) {
                double angle = Math.PI * 2 * i / points;
                Location p = c.clone().add(Math.cos(angle) * radius, 0.15, Math.sin(angle) * radius);
                dot(caster, element, p);
            }
        }
    }

    /** Частицы, орбитирующие вокруг кастера на уровне груди — «сфера». */
    static void orbitSphere(Player caster, Arcana element, double radius) {
        Location c = caster.getLocation().add(0, 1.1, 0);
        for (int i = 0; i < 24; i++) {
            double phi = Math.acos(1 - 2.0 * i / 24);
            double theta = Math.PI * (1 + Math.sqrt(5)) * i;
            double x = Math.sin(phi) * Math.cos(theta) * radius;
            double y = Math.cos(phi) * radius;
            double z = Math.sin(phi) * Math.sin(theta) * radius;
            dot(caster, element, c.clone().add(x, y, z));
        }
    }

    /** Нисходящая колонна частиц сверху в точку (метеор). */
    static void columnDown(Player viewer, Arcana element, Location point, double height) {
        for (double y = height; y >= 0; y -= 0.6) {
            dot(viewer, element, point.clone().add(0, y, 0));
        }
    }

    /** Контур окружности на земле вокруг кастера (заданное число точек). */
    static void circleOutline(Player caster, Arcana element, double radius, int points) {
        Location c = caster.getLocation().add(0, 0.08, 0);
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2 * i / points;
            dot(caster, element, c.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius));
        }
    }

    /**
     * Контур правильного n-угольника (3 — треугольник, 4 — квадрат, и т.д.) на земле
     * вокруг кастера, с произвольным поворотом — рисуется «обходом» по рёбрам, а не
     * просто вершинами, поэтому получается чёткая геометрическая фигура, а не облако точек.
     */
    static void polygon(Player caster, Arcana element, double radius, int sides, double rotationDeg) {
        Location c = caster.getLocation().add(0, 0.08, 0);
        double rot = Math.toRadians(rotationDeg);
        Location[] verts = new Location[sides];
        for (int i = 0; i < sides; i++) {
            double angle = rot + Math.PI * 2 * i / sides;
            verts[i] = c.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
        }
        for (int i = 0; i < sides; i++) {
            Location a = verts[i];
            Location b = verts[(i + 1) % sides];
            double dist = a.distance(b);
            int steps = Math.max(1, (int) (dist / 0.35));
            for (int s = 0; s <= steps; s++) {
                double t = (double) s / steps;
                Location p = a.clone().add(b.toVector().subtract(a.toVector()).multiply(t));
                dot(caster, element, p);
            }
        }
    }

    /**
     * #18f — «магический круг» под кастером при каждом каст-заклинании: окружность +
     * вписанный правильный многоугольник (число сторон растёт с уровнем — 3 → 6),
     * плавно вращающийся во времени. Чисто косметика (без урона/эффектов), чтобы каст
     * смотрелся эффектнее. Вызывается централизованно из {@link ArcanaSystem#cast}.
     */
    static void castSigil(Player caster, Arcana element, int level) {
        int sides = level >= 15 ? 6 : level >= 8 ? 5 : level >= 4 ? 4 : 3;
        double rotation = (System.currentTimeMillis() / 8L) % 360;
        circleOutline(caster, element, 1.3, 30);
        polygon(caster, element, 0.95, sides, rotation);
    }

    /** Крестовидный узор на земле (четыре луча) — альтернатива кольцу для разнообразия. */
    static void crossBurst(Player caster, Arcana element, double length) {
        Location c = caster.getLocation().add(0, 0.1, 0);
        double[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (double[] dir : dirs) {
            for (double d = 0.5; d <= length; d += 0.4) {
                dot(caster, element, c.clone().add(dir[0] * d, 0, dir[1] * d));
            }
        }
    }
}
