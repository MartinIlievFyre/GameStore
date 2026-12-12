import java.math.BigDecimal;
import java.math.RoundingMode;

record Game(int id, String title, String genre, BigDecimal price, int stock) {
    Game {
        title = title.strip();

        genre = genre.strip();
        for (String text : new String[]{title, genre}) {
            if (text.isBlank() || text.length() > 50 || text.chars().anyMatch(Character::isISOControl))
                throw new IllegalArgumentException("Попълни текстовите полета с 1 до 50 знака.");
        }
        if (price.signum() < 0 || price.compareTo(new BigDecimal("999999.99")) > 0 || stock < 0)
            throw new IllegalArgumentException("Допустима цена от 0 до 999999,99 € и неотрицателна наличност.");
        price = price.setScale(2, RoundingMode.UNNECESSARY);
    }

    static Game parse(int id, String[] fields) {
        try {
            String amount = fields[2].strip().replace(',', '.');
            if (!amount.matches("[0-9]{1,6}([.][0-9]{1,2})?")) throw new NumberFormatException();
            return new Game(id, fields[0], fields[1], 
                    new BigDecimal(amount), Integer.parseInt(fields[3].strip()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Въведи цена с до два десетични знака и цяло количество.");
        }
    }

    Object[] row() { return new Object[]{id, title, genre, price, stock}; }
}
