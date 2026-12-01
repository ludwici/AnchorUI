package com.ludwici.anchorui.client.gui.editor;

import com.ludwici.anchorui.api.layout.AnchorLayout;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

public final class EditorSelection {
    private EditorSelection() {
    }

    public static <T> T hit(List<T> handles, Function<T, AnchorLayout.Bounds> bounds, Predicate<T> eligible, double x, double y) {
        for (int index = handles.size() - 1; index >= 0; index--) {
            T handle = handles.get(index);
            if (!eligible.test(handle)) {
                continue;
            }
            AnchorLayout.Bounds b = bounds.apply(handle);
            if (b.width() > 0 && b.height() > 0 && x >= b.x() && x < b.x() + b.width() && y >= b.y() && y < b.y() + b.height()) {
                return handle;
            }
        }
        return null;
    }
}
