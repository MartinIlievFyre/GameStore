import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Locale;

public class App extends JFrame {
    private static final String[] HEAD = {"№", "Заглавие", "Жанр", "Цена (€)", "Бройки"};
    private final DefaultTableModel model = new DefaultTableModel(HEAD, 0) {
        public boolean isCellEditable(int r, int c) { return false; }
        public Class<?> getColumnClass(int c) {
            return switch (c) {
                case 0, 4 -> Integer.class;
                case 3 -> BigDecimal.class;
                default -> String.class;
            };
        }
    };
    private final JTable table = new JTable(model);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
    private static final Color INK = new Color(0x192442), PURPLE = new Color(0x5844D8);
    private static final Color PAPER = new Color(0xF2F4FB), MUTED = new Color(0x536281);
    private final JTextField search = new JTextField(16);
    private final JComboBox<String> genre = new JComboBox<>();
    private final JComboBox<String> stockFilter = new JComboBox<>(new String[]{
            "Всички наличности", "В наличност", "Последни 1–5 бр.", "Изчерпани"});
    private final JLabel titles = new JLabel(), units = new JLabel(), total = new JLabel();
    private boolean loading;

    private JPanel metric(String name, JLabel value, Color accent) {
        JPanel card = new JPanel(new GridLayout(2, 1));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, accent),
                BorderFactory.createEmptyBorder(9, 16, 11, 12)));
        JLabel label = new JLabel(name);
        label.setForeground(MUTED);
        value.setFont(new Font("Segoe UI", Font.BOLD, 22));
        value.setForeground(INK);
        card.add(label);
        card.add(value);
        return card;
    }

    private void styleTable() {
        table.setRowHeight(46);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setBackground(Color.WHITE);
        JTableHeader header = table.getTableHeader();
        header.setPreferredSize(new Dimension(0, 38));
        header.setBackground(new Color(0xE2E7F5));
        header.setForeground(INK);
        header.setFont(new Font("Segoe UI", Font.BOLD, 14));
        DefaultTableCellRenderer cells = new DefaultTableCellRenderer() {
            public Component getTableCellRendererComponent(JTable t, Object value,
                    boolean selected, boolean focus, int row, int col) {
                super.getTableCellRendererComponent(t, value, selected, focus, row, col);
                setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
                setHorizontalAlignment(col == 1 ? LEFT : CENTER);
                setFont(new Font("Segoe UI", col == 1 || col == 4 ? Font.BOLD : Font.PLAIN, 15));
                setBackground(selected ? new Color(0xE1DDFF) : row % 2 == 0 ? Color.WHITE : new Color(0xF8F9FD));
                setForeground(col == 0 ? MUTED : INK);
                if (col == 3) setText(value.toString().replace('.', ','));
                if (col == 4) {
                    int n = (int)value;
                    setText(n == 0 ? "Изчерпано" : n <= 5 ? "Последни " + n : n + " бр.");
                    setForeground(new Color(n == 0 ? 0xB52948 : n <= 5 ? 0x914500 : 0x00715A));
                }
                return this;
            }
        };
        for (int i = 0; i < table.getColumnCount(); i++)
            table.getColumnModel().getColumn(i).setCellRenderer(cells);
    }

    private final Catalog catalog;
    private final JButton edit = new JButton("Редактирай"), remove = new JButton("Изтрий");

    App(Catalog catalog) {
        super("GameStore");
        this.catalog = catalog;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        JPanel body = new JPanel(new BorderLayout(0, 15));
        body.setBorder(BorderFactory.createEmptyBorder(20, 24, 18, 24));
        setContentPane(body);
        JPanel top = new JPanel(new BorderLayout(0, 16));
        body.setBackground(PAPER);
        top.setOpaque(false);
        JPanel banner = new JPanel(new BorderLayout(24, 0));
        banner.setBackground(INK);
        banner.setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));
        JLabel title = new JLabel("GameStore");
        title.setFont(new Font("Segoe UI", Font.BOLD, 27));
        title.setForeground(Color.WHITE);
        banner.add(title, BorderLayout.WEST);
        JLabel section = new JLabel("КАТАЛОГ  /  ИГРИ");
        section.setForeground(new Color(0xC0C9ED));
        banner.add(section);
        JLabel mode = new JLabel(catalog instanceof SqlCatalog ? "●  SQL Server" : "●  Демо режим");
        mode.setForeground(new Color(0x75E6D0));
        banner.add(mode, BorderLayout.EAST);
        top.add(banner, BorderLayout.NORTH);
        JPanel metrics = new JPanel(new GridLayout(1, 3, 14, 0));
        metrics.setOpaque(false);
        metrics.add(metric("Показани заглавия", titles, PURPLE));
        metrics.add(metric("Налични бройки", units, new Color(0x0C9985)));
        metrics.add(metric("Обща стойност", total, new Color(0x417ADE)));
        top.add(metrics);
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 9, 0));
        tools.setOpaque(false);
        tools.add(new JLabel("Търси"));
        search.setToolTipText("Заглавие или жанр");
        search.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xC4CCE0)), BorderFactory.createEmptyBorder(6,9,6,9)));
        tools.add(search);
        genre.setPreferredSize(new Dimension(172, 34));
        stockFilter.setPreferredSize(new Dimension(178, 34));
        genre.addActionListener(e -> filter());
        stockFilter.addActionListener(e -> filter());
        tools.add(genre);
        tools.add(stockFilter);
        JButton clear = new JButton("Изчисти филтрите");
        clear.addActionListener(e -> resetFilters());
        tools.add(clear);
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { filter(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { filter(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { filter(); }
        });
        JButton add = new JButton("+ Добави игра"), refresh = new JButton("Обнови");
        add.addActionListener(e -> form(false));
        edit.addActionListener(e -> form(true));
        remove.addActionListener(e -> delete());
        refresh.addActionListener(e -> reload());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 9, 0));
        actions.setOpaque(false);
        for (JButton b : new JButton[]{add, edit, remove, refresh, clear}) {
            b.setBackground(b == add ? PURPLE : Color.WHITE);
            b.setForeground(b == add ? Color.WHITE : b == remove ? new Color(0xAD2345) : INK);
            b.setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            if (b != clear) actions.add(b);
        }
        body.add(actions, BorderLayout.SOUTH);
        top.add(tools, BorderLayout.SOUTH);
        body.add(top, BorderLayout.NORTH);
        styleTable();
        table.setRowSorter(sorter);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setSelectionBackground(new Color(206, 232, 247));
        table.setSelectionForeground(Color.BLACK);
        table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(1).setPreferredWidth(230);
        table.getColumnModel().getColumn(0).setMaxWidth(95);
        table.getSelectionModel().addListSelectionListener(e -> selection());
        table.addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                if (row < 0) table.clearSelection();
                else if (SwingUtilities.isRightMouseButton(e)) table.setRowSelectionInterval(row, row);
            }
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) form(true);
            }
        });
        JMenuBar bar = new JMenuBar();
        JMenu menu = new JMenu("Каталог");
        JPopupMenu popup = new JPopupMenu();
        for (JButton b : new JButton[]{add, edit, remove, refresh}) {
            Action action = new AbstractAction(b.getText()) {
                public void actionPerformed(ActionEvent e) { b.doClick(); }
            };
            menu.add(action);
            popup.add(action);
        }
        menu.addSeparator();
        menu.add("Изход").addActionListener(e -> dispose());
        bar.add(menu);
        setJMenuBar(bar);
        table.setComponentPopupMenu(popup);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(new Color(0xDCE2EF)));
        body.add(scroll);
        setMinimumSize(new Dimension(940, 545));
        setSize(1040, 660);
        setLocationRelativeTo(null);
        reload();
    }

    private void selection() {
        edit.setEnabled(table.getSelectedRow() >= 0);
        remove.setEnabled(edit.isEnabled());
    }

    private void resetFilters() {
        search.setText("");
        if (genre.getItemCount() > 0) genre.setSelectedIndex(0);
        stockFilter.setSelectedIndex(0);
    }

    private void filter() {
        if (loading) return;
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        sorter.setRowFilter(new RowFilter<DefaultTableModel, Integer>() {
            public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> row) {
                String category = row.getStringValue(2);
                if (genre.getSelectedIndex() > 0 && !category.equals(genre.getSelectedItem())) return false;
                int n = (int)row.getValue(4);
                boolean matches = switch (stockFilter.getSelectedIndex()) {
                    case 1 -> n > 0;
                    case 2 -> n > 0 && n <= 5;
                    case 3 -> n == 0;
                    default -> true;
                };
                return matches && (row.getStringValue(1).toLowerCase(Locale.ROOT).contains(query)
                        || category.toLowerCase(Locale.ROOT).contains(query));
            }
        });
        long count = 0;
        BigDecimal value = BigDecimal.ZERO;
        for (int i = 0; i < table.getRowCount(); i++) {
            int stock = (int)table.getValueAt(i, 4);
            count += stock;
            value = value.add(((BigDecimal)table.getValueAt(i, 3)).multiply(BigDecimal.valueOf(stock)));
        }
        titles.setText(table.getRowCount() + " от " + model.getRowCount());
        units.setText(Long.toString(count));
        total.setText(String.format(Locale.forLanguageTag("bg-BG"), "%,.2f €", value));
        selection();
    }

    private void reload() {
        try {
            var games = catalog.all();
            Object previous = genre.getSelectedItem();
            loading = true;
            genre.removeAllItems();
            genre.addItem("Всички жанрове");
            games.stream().map(Game::genre).distinct().sorted().forEach(genre::addItem);
            if (previous != null) genre.setSelectedItem(previous);
            loading = false;
            model.setRowCount(0);
            for (Game g : games) model.addRow(g.row());
            filter();
        } catch (Exception e) { error(e); }
    }

    private void form(boolean editing) {
        int row = table.getSelectedRow();
        if (editing && row < 0) return;
        int id = editing ? (int)table.getValueAt(row, 0) : 0;
        JPanel panel = new JPanel(new GridLayout(4, 2, 10, 8));
        JTextField[] inputs = new JTextField[4];
        for (int i = 0; i < 4; i++) {
            panel.add(new JLabel(HEAD[i+1]));
            inputs[i] = new JTextField(editing ? table.getValueAt(row, i+1).toString() : "", 20);
            panel.add(inputs[i]);
        }
        while (JOptionPane.showConfirmDialog(this, panel, editing ? "Редакция" : "Нова игра",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                String[] fields = new String[4];
                for (int i = 0; i < 4; i++) fields[i] = inputs[i].getText();
                catalog.save(Game.parse(id, fields), !editing);
                resetFilters();
                reload();
                return;
            } catch (Exception e) { error(e); }
        }
    }

    private void delete() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        if (JOptionPane.showConfirmDialog(this, "Да изтрия ли „" + table.getValueAt(row, 1) + "“?",
                "Изтриване", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            catalog.delete((int)table.getValueAt(row, 0));
            reload();
        } catch (Exception e) { error(e); }
    }

    private static void error(Throwable e) {
        JOptionPane.showMessageDialog(null, e.toString(), "Проблем", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            for (String key : new String[]{"Button", "Label", "TextField", "ComboBox", "Menu", "MenuItem"})
                UIManager.put(key + ".font", new Font("Segoe UI", Font.PLAIN, 14));
            UIManager.put("Button.gradient", null);
            UIManager.put("Button.select", new Color(0xA8A1EA));
            JTextField port = new JTextField(System.getenv().getOrDefault("GAMESTORE_PORT", "1433"));

            Object[] fields = {"SQL Server на този компютър", "TCP порт", port,
                    "Вход с текущия Windows профил"};
            String[] options = {"Вход в SQL Server", "Демо без SQL", "Изход"};
            while (true) {
                int mode = JOptionPane.showOptionDialog(null, fields, "GameStore • Вход",
                        JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
                if (mode != 0 && mode != 1) return;
                try {
                    Catalog db = mode == 0 ? new SqlCatalog(Integer.parseInt(port.getText().strip()))
                            : new DemoCatalog(Path.of("demo.tsv"));
                    new App(db).setVisible(true);
                    return;
                } catch (Exception | LinkageError e) { error(e); }

            }
        });
    }
}
