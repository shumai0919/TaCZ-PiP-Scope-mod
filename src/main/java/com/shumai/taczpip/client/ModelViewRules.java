package com.shumai.taczpip.client;

import java.util.function.IntFunction;

/** Map visual zoom stages to a stable stage without changing the selected sight. */
public final class ModelViewRules {
    private ModelViewRules() {}
    public static int stage(int original, boolean hybrid, int[] views, int zoomCount,
                            IntFunction<?> viewPath) {
        if (original < 0) return original;
        if (!hybrid) return 0;
        // Unknown or inconsistent pack data: preserve TaCZ's selection.
        if (views == null || views.length == 0 || zoomCount <= 0)
            return original;
        int view = views[original % views.length];
        if (view <= 0) return original;
        // TaCZ stores a cumulative switch counter, NOT a bounded stage index.
        // Match its views[counter % views.length], including after many cycles.
        // TaCZ returns the first stored path for an absent numbered view.
        // Two different view IDs can therefore aim through the very same node.
        int selected = original % views.length;
        if (selected == 0) return 0;
        Object path = viewPath.apply(view - 1);
        for (int i = 0; i < selected; i++) {
            if (views[i] == view) return i;
            if (path != null && views[i] > 0 && viewPath.apply(views[i] - 1) == path) return i;
        }
        return selected;
    }
}
