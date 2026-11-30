package com.guitartutorial.entity;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PlaylistTest {

    private static List<String> order(Playlist p) {
        return p.getTutorials().stream().map(PlaylistTutorial::getTutorialId).toList();
    }

    private static List<Integer> positions(Playlist p) {
        return p.getTutorials().stream().map(PlaylistTutorial::getOrdinalPosition).toList();
    }

    @Test
    void reorderPutsListedItemsFirstAndKeepsTheRest() {
        Playlist p = new Playlist(1L, "x");
        List.of("a", "b", "c", "d").forEach(p::add);
        p.reorder(List.of("c", "a", "unknown", "c"));
        assertThat(order(p)).containsExactly("c", "a", "b", "d");
        assertThat(positions(p)).containsExactly(0, 1, 2, 3);
    }

    @Test
    void removeRenumbers() {
        Playlist p = new Playlist(1L, "x");
        List.of("a", "b", "c").forEach(p::add);
        assertThat(p.remove("b")).isTrue();
        assertThat(p.remove("zzz")).isFalse();
        assertThat(order(p)).containsExactly("a", "c");
        assertThat(positions(p)).containsExactly(0, 1);
    }
}
