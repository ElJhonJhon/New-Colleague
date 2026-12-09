package com.newcolleague.mod.client.book;

import com.newcolleague.mod.book.BookProgressionData;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Caché del lado cliente con las entradas desbloqueadas del libro guía.
 */
public final class ClientBookProgression {

    private static volatile Set<String> unlockedIds = Set.of(BookProgressionData.INTRO);

    private ClientBookProgression() {}

    public static void setUnlockedIds(List<String> ids) {
        Set<String> next = new LinkedHashSet<>();
        next.add(BookProgressionData.INTRO);
        if (ids != null) {
            next.addAll(ids);
        }
        unlockedIds = Collections.unmodifiableSet(next);
    }

    public static boolean isUnlocked(String unlockId) {
        if (unlockId == null || unlockId.isBlank() || BookProgressionData.INTRO.equals(unlockId)) {
            return true;
        }
        return unlockedIds.contains(unlockId);
    }

    public static int getUnlockedCount(List<String> trackedIds) {
        int count = 0;
        for (String id : trackedIds) {
            if (isUnlocked(id)) {
                count++;
            }
        }
        return count;
    }
}
