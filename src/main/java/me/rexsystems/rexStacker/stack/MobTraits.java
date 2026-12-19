package me.rexsystems.rexStacker.stack;

import org.bukkit.Keyed;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Collects what makes two mobs of the same type look or behave differently (colour, size,
 * variant, profession...). Getters are found once per entity class, so new mob variants in
 * future Minecraft versions are picked up without an update.
 */
final class MobTraits {

    /** No-argument getters whose value must match for two mobs to share a stack. */
    private static final String[] TRAIT_GETTERS = {
            "getVariant", "getColor", "getStyle", "getCatType", "getRabbitType", "getFoxType",
            "getMainGene", "getHiddenGene", "getPattern", "getBodyColor", "getPatternColor",
            "getProfession", "getVillagerType", "getVillagerLevel", "getSize", "getSoundVariant",
            "isSheared", "isPowered", "isScreaming", "hasLeftHorn", "hasRightHorn", "hasNectar",
            "hasStung", "isImmuneToZombification", "isAbleToHunt", "isConverting", "getHive",
            "isPlayerCreated", "isTrusting", "isPumpkin", "isShivering", "getCollarColor",
            "isCarryingChest", "hasSaddle", "isTamed", "getPuffState", "isInvisible", "isGlowing"
    };

    private static final Map<Class<?>, List<MethodHandle>> CACHE = new ConcurrentHashMap<>();
    private static final MethodHandles.Lookup LOOKUP = MethodHandles.publicLookup();

    private MobTraits() {
    }

    static List<Object> of(Mob mob, boolean babiesWithAdults, boolean matchEquipment) {
        List<Object> traits = new ArrayList<>(12);
        traits.add(mob.getType());
        if (!babiesWithAdults && mob instanceof Ageable ageable) {
            traits.add(ageable.isAdult());
        }
        traits.add(mob.isAware());
        for (MethodHandle getter : getters(mob.getClass())) {
            traits.add(read(getter, mob));
        }
        if (matchEquipment) {
            addEquipment(mob, traits);
        }
        return traits;
    }

    private static Object read(MethodHandle getter, Object target) {
        try {
            Object value = getter.invoke(target);
            if (value instanceof Keyed keyed) {
                return keyed.getKey().toString();
            }
            if (value instanceof Enum<?> constant) {
                return constant.name();
            }
            return value;
        } catch (Throwable ignored) {
            return "?";
        }
    }

    private static List<MethodHandle> getters(Class<?> type) {
        return CACHE.computeIfAbsent(type, MobTraits::find);
    }

    private static List<MethodHandle> find(Class<?> type) {
        List<MethodHandle> found = new ArrayList<>();
        for (String name : TRAIT_GETTERS) {
            try {
                Method method = type.getMethod(name);
                if (method.getReturnType() == void.class || Modifier.isStatic(method.getModifiers())) {
                    continue;
                }
                // Call through the public API interface that declares it, not the server class.
                Class<?> owner = apiOwner(method, type);
                MethodHandle handle = LOOKUP.findVirtual(owner, name, MethodType.methodType(method.getReturnType()));
                found.add(handle);
            } catch (ReflectiveOperationException | SecurityException | IllegalArgumentException ignored) {
                // Not present on this mob or this version.
            }
        }
        return List.copyOf(found);
    }

    private static Class<?> apiOwner(Method method, Class<?> type) {
        for (Class<?> api : allInterfaces(type)) {
            try {
                api.getMethod(method.getName());
                if (api.getName().startsWith("org.bukkit.") || api.getName().startsWith("io.papermc.")
                        || api.getName().startsWith("com.destroystokyo.")) {
                    return api;
                }
            } catch (NoSuchMethodException ignored) {
                // keep looking
            }
        }
        return method.getDeclaringClass();
    }

    private static List<Class<?>> allInterfaces(Class<?> type) {
        List<Class<?>> out = new ArrayList<>();
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            collect(current, out);
        }
        return out;
    }

    private static void collect(Class<?> type, List<Class<?>> out) {
        for (Class<?> api : type.getInterfaces()) {
            if (!out.contains(api)) {
                out.add(api);
                collect(api, out);
            }
        }
    }

    private static void addEquipment(LivingEntity entity, List<Object> traits) {
        EntityEquipment equipment = entity.getEquipment();
        if (equipment == null) {
            return;
        }
        traits.add(type(equipment.getItemInMainHand()));
        traits.add(type(equipment.getItemInOffHand()));
        traits.add(type(equipment.getHelmet()));
        traits.add(type(equipment.getChestplate()));
        traits.add(type(equipment.getLeggings()));
        traits.add(type(equipment.getBoots()));
    }

    private static Object type(ItemStack item) {
        return item == null ? "AIR" : item.getType().name();
    }

    static boolean same(List<Object> a, List<Object> b) {
        return Objects.equals(a, b);
    }
}
