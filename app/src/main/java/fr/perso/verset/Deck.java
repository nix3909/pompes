package fr.perso.verset;

import java.util.Random;

/** Pioche sans répétition : tous les versets passent une fois avant de revenir. Java pur. */
public final class Deck {
    /** Indice tiré pour la position demandée dans le mélange « seed » d'un paquet de « size » cartes. */
    public static int card(int size, long seed, int position) {
        int[] order = new int[size];
        for (int i = 0; i < size; i++) order[i] = i;
        Random random = new Random(seed);
        for (int i = 0; i <= position % size; i++) {
            int j = i + random.nextInt(size - i), t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
        return order[position % size];
    }
}
