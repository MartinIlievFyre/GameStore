import java.util.*;
import java.nio.file.*;
import java.sql.*;

interface Catalog {
    List<Game> all() throws Exception;
    void save(Game game, boolean adding) throws Exception;
    void delete(int id) throws Exception;
}

class SqlCatalog implements Catalog {
    private final String url;
    private final Properties login = new Properties();

    SqlCatalog(int port) throws SQLException {
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Невалиден порт.");
        url = "jdbc:sqlserver://localhost:" + port
                + ";encrypt=true;trustServerCertificate=true;loginTimeout=5;databaseName=gamestore";
        login.setProperty("integratedSecurity", "true");
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.executeQuery("SELECT TOP 0 id,title,genre,price,quantity FROM dbo.games").close();
        }
    }

    private Connection connect() throws SQLException { return DriverManager.getConnection(url, login); }

    public List<Game> all() throws SQLException {
        List<Game> games = new ArrayList<>();
        try (Connection c = connect(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT id,COALESCE(NULLIF(TRIM(title),''),'-'),"
                     + "COALESCE(NULLIF(TRIM(genre),''),'-'),CAST(COALESCE(price,0) AS decimal(8,2)),"
                     + "COALESCE(quantity,0) FROM dbo.games ORDER BY id")) {
            while (r.next()) games.add(new Game(r.getInt(1), r.getString(2), r.getString(3),
                    r.getBigDecimal(4), r.getInt(5)));
        }
        return games;
    }

    public void save(Game g, boolean adding) throws SQLException {
        // id is a primary key without IDENTITY. Allocate it in the same locked statement.
        String sql = adding
                ? "INSERT INTO dbo.games(id,title,genre,price,quantity) "
                  + "SELECT COALESCE(MAX(id),0)+1,?,?,?,? FROM dbo.games WITH (UPDLOCK,HOLDLOCK)"
                : "UPDATE dbo.games SET title=?,genre=?,price=?,quantity=? WHERE id=?";
        try (Connection c = connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setNString(1, g.title());
            p.setNString(2, g.genre());
            p.setBigDecimal(3, g.price());
            p.setInt(4, g.stock());
            if (!adding) p.setInt(5, g.id());
            check(p);
        }
    }

    public void delete(int id) throws SQLException {
        try (Connection c = connect(); PreparedStatement p = c.prepareStatement("DELETE FROM dbo.games WHERE id=?")) {
            p.setInt(1, id);
            check(p);
        }
    }

    private void check(PreparedStatement p) throws SQLException {
        if (p.executeUpdate() != 1) throw new SQLException("Записът липсва. Обнови таблицата.");
    }
}

class DemoCatalog implements Catalog {
    private final Path file;
    DemoCatalog(Path file) throws Exception {
        this.file = file;
        if (!Files.exists(file)) Files.write(file, List.of(
            "1\tHades\tЕкшън\t24.99\t8",
            "2\tStardew Valley\tСимулация\t14.99\t12",
            "3\tGran Turismo 7\tСъстезания\t59.90\t0",
            "4\tForza Horizon 5\tСъстезания\t39.90\t5"), StandardOpenOption.CREATE_NEW);
    }

    public List<Game> all() throws Exception {
        List<Game> list = new ArrayList<>();
        for (String line : Files.readAllLines(file)) {
            String[] parts = line.split("\t");
            list.add(Game.parse(Integer.parseInt(parts[0]), Arrays.copyOfRange(parts, 1, 5)));
        }
        return list;
    }

    public void save(Game g, boolean adding) throws Exception {
        List<Game> list = all();
        if (adding) {
            int id = list.stream().mapToInt(Game::id).max().orElse(0) + 1;
            list.add(new Game(id, g.title(), g.genre(), g.price(), g.stock()));
        } else {
            if (list.stream().noneMatch(x -> x.id() == g.id())) throw new IllegalStateException("Липсващ запис.");
            list.replaceAll(x -> x.id() == g.id() ? g : x);
        }
        write(list);
    }

    public void delete(int id) throws Exception {
        List<Game> list = all();
        list.removeIf(x -> x.id() == id);
        write(list);
    }

    private void write(List<Game> list) throws Exception {
        Path tmp = Files.createTempFile(file.toAbsolutePath().getParent(), "games", ".tmp");
        Files.write(tmp, list.stream().map(g -> String.join("\t", ""+g.id(), g.title(),
                g.genre(), ""+g.price(), ""+g.stock())).toList());
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
