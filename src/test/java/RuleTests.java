import com.abhishekydv.arksurvival.engrams.Engram;
import com.abhishekydv.arksurvival.leveling.LevelCurve;
import com.abhishekydv.arksurvival.player.PlayerProfile;
import com.abhishekydv.arksurvival.stats.*;
import com.abhishekydv.arksurvival.weight.WeightRules;
import java.util.List;

public class RuleTests {
    static int count;
    static void check(boolean ok, String name) {
        count++;
        if (!ok) throw new AssertionError(name);
    }
    public static void main(String[] args) {
        LevelCurve c = new LevelCurve(5, 100, 1, 1, 8);
        PlayerProfile p = new PlayerProfile();
        check(p.addXp(99, c) == 0 && p.level == 1, "below threshold");
        check(p.addXp(1, c) == 1 && p.level == 2 && p.xp == 0, "exact threshold");
        check(p.statPoints == 1 && p.engramPoints == 8, "rewards");
        check(p.addXp(-50, c) == 0 && p.xp == 0, "negative xp ignored");
        check(p.addXp(Long.MAX_VALUE, c) == 3 && p.level == 5 && p.xp == 0, "cap");
        check(p.addXp(10, c) == 0, "no xp at cap");

        StatRule r = new StatRule(100, 10, 115);
        check(p.allocate(Stat.WEIGHT, r) && r.value(p.points(Stat.WEIGHT)) == 110, "allocate");
        check(p.allocate(Stat.WEIGHT, r) && r.value(p.points(Stat.WEIGHT)) == 115, "clamp");
        int left = p.statPoints;
        check(!p.allocate(Stat.WEIGHT, r) && p.statPoints == left, "max keeps point");
        p.statPoints = 0;
        check(!p.allocate(Stat.HEALTH, r), "no points");
        try { new StatRule(0, 1, 2); check(false, "bad rule accepted"); }
        catch (IllegalArgumentException e) { count++; }

        Engram a = new Engram("a", 1, 3, List.of());
        Engram b = new Engram("b", 1, 3, List.of("a"));
        check(p.unlock(b) == PlayerProfile.Unlock.PREREQUISITE, "prerequisite");
        check(p.unlock(new Engram("h", 99, 1, List.of())) == PlayerProfile.Unlock.LEVEL, "level gate");
        check(p.unlock(a) == PlayerProfile.Unlock.OK, "unlock");
        check(p.unlock(a) == PlayerProfile.Unlock.ALREADY, "no double spend");
        p.engramPoints = 2;
        check(p.unlock(b) == PlayerProfile.Unlock.POINTS && p.engramPoints == 2, "points");

        check(WeightRules.speedFactor(50, 100, .75) == 1, "light");
        check(Math.abs(WeightRules.speedFactor(87.5, 100, .75) - .5) < 1e-9, "heavy");
        check(WeightRules.speedFactor(150, 100, .75) == 0, "overloaded");
        System.out.println("PASS: " + count + " checks");
    }
}
