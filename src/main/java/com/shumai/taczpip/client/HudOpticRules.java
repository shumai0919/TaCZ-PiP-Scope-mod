package com.shumai.taczpip.client;

import java.util.function.Function;
import java.util.function.Predicate;

/** An emissive aperture can also belong to a physical scope with its own ring. */
public final class HudOpticRules {
    private HudOpticRules() {}
    public static <T> boolean useNativeHud(T root, T ring, Function<T, ? extends Iterable<T>> children,
                                          Predicate<T> geometry, Predicate<T> illuminated) {
        // A HUD can group unrelated gun parts under an empty ocular_ring anchor.
        // Only geometry on the ring itself is evidence of a physical aperture.
        return !geometry.test(root) && (ring == null || !geometry.test(ring))
                && classify(root,false,children,geometry,illuminated)==1;
    }
    private static <T> int classify(T node, boolean inherited, Function<T, ? extends Iterable<T>> children,
                                    Predicate<T> geometry, Predicate<T> illuminated) {
        boolean lit=inherited||illuminated.test(node);
        int result=geometry.test(node)?(lit?1:2):0;
        for(T child:children.apply(node)) result|=classify(child,lit,children,geometry,illuminated);
        return result;
    }
}
