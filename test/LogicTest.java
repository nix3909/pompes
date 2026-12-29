import fr.perso.verset.Deck;
import fr.perso.verset.Gate;

public class LogicTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    public static void main(String[] args) {
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int i = 0; i < 500; i++) seen.add(Deck.card(500, 42, i));
        check(seen.size() == 500, "pas de répétition");

        Gate g = new Gate();
        check(g.opened("a", true, 0, 1000), "première ouverture");
        check(!g.opened("a", true, 0, 2000), "toujours dans la même appli");
        g.finished("a", 16000);
        check(!g.opened("home", false, 0, 20000), "accueil");
        check(g.opened("a", true, 0, 30000), "réouverture");
        g.finished("a", 45000);
        g.opened("camera", false, 0, 46000);
        check(!g.opened("a", true, 0, 47000), "aller-retour éclair");
        g.opened("home", false, 0, 50000);
        check(!g.opened("a", true, 60000, 60000), "délai pas encore passé");
        g.opened("home", false, 0, 100000);
        check(g.opened("a", true, 60000, 110000), "délai passé");
        g.opened("home", false, 0, 111000);
        check(g.opened("b", true, 0, 112000), "autre appli");
        g.opened("home", false, 0, 112500);
        check(g.opened("b", true, 0, 113000), "parti avant la fin : le verset revient");
        System.out.println("Logique : OK");
    }
}
