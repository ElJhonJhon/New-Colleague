package com.newcolleague.mod.book;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Estado persistente por jugador para el Modo Progresivo del libro guía.
 */
public record BookProgressionData(Set<String> unlockedIds, boolean starterBookGiven) {

    public static final String INTRO = "intro";
    public static final String BACULO = "baculo";
    public static final String BEAST_SPIKE = "beast_spike";
    public static final String TRIBUS_KOBOLDS = "tribus_kobolds";
    public static final String PROFESSIONS = "professions";
    public static final String QUEEN_DIPLOMACY = "queen_diplomacy";

    public static final List<String> ALL_UNLOCK_IDS = List.of(
            INTRO,
            BACULO,
            BEAST_SPIKE,
            TRIBUS_KOBOLDS,
            PROFESSIONS,
            QUEEN_DIPLOMACY
    );

    public static final MapCodec<BookProgressionData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.listOf()
                    .optionalFieldOf("unlocked_ids", List.of(INTRO))
                    .xmap(list -> (Set<String>) new LinkedHashSet<>(list), ArrayList::new)
                    .forGetter(BookProgressionData::unlockedIds),
            Codec.BOOL.optionalFieldOf("starter_book_given", false)
                    .forGetter(BookProgressionData::starterBookGiven)
    ).apply(instance, BookProgressionData::new));

    public static BookProgressionData createDefault() {
        Set<String> initial = new LinkedHashSet<>();
        initial.add(INTRO);
        return new BookProgressionData(Collections.unmodifiableSet(initial), false);
    }

    public boolean isUnlocked(String id) {
        if (id == null || id.isBlank() || INTRO.equals(id)) {
            return true;
        }
        return this.unlockedIds.contains(id);
    }

    public BookProgressionData withUnlocked(String id) {
        if (id == null || id.isBlank() || this.unlockedIds.contains(id)) {
            return this;
        }
        Set<String> copy = new LinkedHashSet<>(this.unlockedIds);
        copy.add(INTRO);
        copy.add(id);
        return new BookProgressionData(Collections.unmodifiableSet(copy), this.starterBookGiven);
    }

    public BookProgressionData withAllUnlocked() {
        Set<String> copy = new LinkedHashSet<>(ALL_UNLOCK_IDS);
        return new BookProgressionData(Collections.unmodifiableSet(copy), this.starterBookGiven);
    }

    public BookProgressionData withReset() {
        Set<String> copy = new LinkedHashSet<>();
        copy.add(INTRO);
        return new BookProgressionData(Collections.unmodifiableSet(copy), this.starterBookGiven);
    }

    public BookProgressionData withStarterBookGiven(boolean given) {
        if (this.starterBookGiven == given) {
            return this;
        }
        return new BookProgressionData(this.unlockedIds, given);
    }
}
