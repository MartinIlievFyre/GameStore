import java.nio.file.*;

public class CatalogTest {
    public static void main(String[] args) throws Exception {
        Path path = Files.createTempDirectory("games").resolve("demo.tsv");
        Catalog db = new DemoCatalog(path);
        int n = db.all().size();
        String[] data = {"Тест '1'", "Ролева", "12,50", "2"};
        db.save(Game.parse(0, data), true);
        db = new DemoCatalog(path);
        Game saved = db.all().get(n);
        if (!saved.title().equals(data[0]) || !saved.price().toString().equals("12.50")) throw new AssertionError();
        data[3] = "0";
        db.save(Game.parse(saved.id(), data), false);
        if (db.all().get(n).stock() != 0) throw new AssertionError();
        db.delete(saved.id());
        if (db.all().size() != n) throw new AssertionError();
        for (String invalid : new String[]{"-1", "3.141", "abc", "", "1000000"}) {
            data[2] = invalid;
            reject(data);
        }
        data[2] = "1";
        data[3] = "-1";
        reject(data);
        data[3] = "2";
        data[0] = " ";
        reject(data);
        Files.delete(path);
        Files.delete(path.getParent());
        System.out.println("PASS: create, reopen, edit, delete, validation");
    }

    static void reject(String[] data) {
        try { Game.parse(0, data); throw new AssertionError(); }
        catch (IllegalArgumentException expected) { }
    }
}
