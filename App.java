import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Locale;

public class App extends JFrame {
    private static final String[] HEAD = {"ID", "Заглавие", "Жанр", "Цена", "Наличност"};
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
    private static final Color INK = new Color(0x192442), PURPLE = new Color(0x6146DE);
    private static final Color PAPER = new Color(0xF3F4FA), MUTED = new Color(0x536281);
    private final JTextField search = new JTextField(14) {
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getText().isEmpty() && !hasFocus()) {
                g.setColor(MUTED);
                g.drawString("Търси заглавие или жанр", 2, getHeight()/2+5);
            }
        }
    };
    private final JComboBox<String> genre = new JComboBox<>();
    private final JComboBox<String> stockFilter = new JComboBox<>(new String[]{
            "Всички наличности", "В наличност", "Последни 1–5 бр.", "Изчерпани"});
    private final JLabel titles = new JLabel(), units = new JLabel(), total = new JLabel();
    private boolean loading;

    private JPanel metric(String name, JLabel value, Color accent) {
        JPanel card = new Surface(new BorderLayout(15, 0), Color.WHITE);
        card.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));
        JLabel symbol = new JLabel(new Glyph(value == titles ? 0 : value == units ? 1 : 2, accent));
        card.add(symbol, BorderLayout.WEST);
        JPanel text = new JPanel(new GridLayout(2, 1));
        text.setOpaque(false);
        JLabel label = new JLabel(name);
        label.setForeground(MUTED);
        value.setFont(new Font("Segoe UI", Font.BOLD, 22));
        value.setForeground(INK);
        text.add(label);
        text.add(value);
        card.add(text);
        return card;
    }

    private void styleTable() {
        table.setRowHeight(52);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setBackground(Color.WHITE);
        JTableHeader header = table.getTableHeader();
        header.setPreferredSize(new Dimension(0, 38));
        header.setDefaultRenderer((t, v, selected, focused, row, col) -> {
            String arrow = "";
            if (!sorter.getSortKeys().isEmpty()) {
                RowSorter.SortKey key = sorter.getSortKeys().get(0);
                if (key.getColumn() == col) arrow = key.getSortOrder() == SortOrder.ASCENDING ? "  ↑" : "  ↓";
            }
            JLabel label = new JLabel(v + arrow, col == 1 ? SwingConstants.LEFT : SwingConstants.CENTER);
            label.setFont(new Font("Segoe UI", Font.BOLD, 13));
            label.setForeground(MUTED);
            label.setOpaque(true);
            label.setBackground(new Color(0xEDEFF8));
            label.setBorder(BorderFactory.createEmptyBorder(0,12,0,12));
            return label;
        });
        DefaultTableCellRenderer cells = new DefaultTableCellRenderer() {
            private Color badge;
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = Surface.smooth(graphics);
                g.setColor(getBackground());
                g.fillRect(0,0,getWidth(),getHeight());
                if (badge != null) {
                    int w = Math.min(getWidth()-10, g.getFontMetrics(getFont()).stringWidth(getText())+26);
                    g.setColor(badge);
                    g.fillRoundRect((getWidth()-w)/2,(getHeight()-28)/2,w,28,28,28);
                }
                g.dispose();
                super.paintComponent(graphics);
            }
            public Component getTableCellRendererComponent(JTable t, Object value,
                    boolean selected, boolean focus, int row, int col) {
                super.getTableCellRendererComponent(t, value, selected, focus, row, col);
                setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
                badge = null;
                setOpaque(false);
                setIcon(null);
                setToolTipText(value.toString());
                setHorizontalAlignment(col == 1 ? LEFT : CENTER);
                setFont(new Font("Segoe UI", col == 1 || col == 4 ? Font.BOLD : Font.PLAIN, 15));
                setBackground(selected ? new Color(0xE1DDFF) : row % 2 == 0 ? Color.WHITE : new Color(0xF8F9FD));
                setForeground(col == 0 ? MUTED : INK);
                if (col == 1) {
                    setIcon(new Glyph(3, Color.getHSBColor(Math.floorMod(value.hashCode(),360)/360f,0.65f,0.72f)));
                    setIconTextGap(12);
                }
                if (col == 2) {
                    badge = new Color(0xEEE9FF);
                    setForeground(new Color(0x5939AB));
                    setFont(new Font("Segoe UI",Font.BOLD,13));
                }
                if (col == 3) setText(value.toString().replace('.', ',') + " €");
                if (col == 4) {
                    int n = (int)value;
                    badge = new Color(n == 0 ? 0xFFE6EC : n <= 5 ? 0xFFF0D7 : 0xDCF8EF);
                    setFont(new Font("Segoe UI",Font.BOLD,13));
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
    private final JButton edit = new SoftButton("Редактирай"), remove = new SoftButton("Изтрий");

    App(Catalog catalog) {
        super("GameStore — каталог за видеоигри  |  Мартин Емилов Илиев  |  ФН 24180037");
        this.catalog = catalog;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        JPanel body = new JPanel(new BorderLayout(0, 15));
        body.setBorder(BorderFactory.createEmptyBorder(20, 24, 18, 24));
        setContentPane(body);
        JPanel top = new JPanel(new BorderLayout(0, 16));
        body.setBackground(PAPER);
        top.setOpaque(false);
        JPanel banner = new Landscape();
        banner.setBackground(INK);
        banner.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));
        JLabel title = new JLabel("GameStore");
        title.setFont(new Font("Segoe UI", Font.BOLD, 30));
        title.setForeground(Color.WHITE);
        banner.add(title, BorderLayout.WEST);
        JLabel section = new JLabel("Каталог на игрите");
        section.setForeground(new Color(0xC0C9ED));
        section.setFont(new Font("Segoe UI",Font.PLAIN,16));
        banner.add(section);
        JLabel mode = new JLabel(catalog instanceof SqlCatalog ? "●  SQL Server" : "●  Демо режим");
        mode.setHorizontalAlignment(SwingConstants.CENTER); mode.setPreferredSize(new Dimension(115,38)); mode.setForeground(new Color(0xADFFEA));
        banner.add(mode, BorderLayout.EAST);
        top.add(banner, BorderLayout.NORTH);
        JPanel metrics = new JPanel(new GridLayout(1, 3, 14, 0));
        metrics.setOpaque(false);
        metrics.add(metric("Показани заглавия", titles, PURPLE));
        metrics.add(metric("Налични бройки", units, new Color(0x0C9985)));
        metrics.add(metric("Обща стойност", total, new Color(0x3867D6)));
        top.add(metrics);
        JPanel tools = new JPanel(new BorderLayout(12,0));
        tools.setOpaque(false);
        JPanel searchBox = new Surface(new BorderLayout(8,0), Color.WHITE);
        searchBox.setBorder(BorderFactory.createEmptyBorder(0,14,0,12));
        searchBox.add(new JLabel(new Glyph(4, MUTED)), BorderLayout.WEST);
        search.setToolTipText("Търси по заглавие или жанр");
        search.setBorder(BorderFactory.createEmptyBorder(6,0,6,0));
        searchBox.add(search);
        tools.add(searchBox);
        JPanel choices = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        choices.setOpaque(false);
        tools.add(choices, BorderLayout.EAST);
        for (JComboBox<String> box : java.util.List.of(genre, stockFilter)) {
            box.setPreferredSize(new Dimension(184, 38));
            box.setBackground(Color.WHITE);
            box.setForeground(INK);
            box.setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
                protected JButton createArrowButton() {
                    JButton arrow = new JButton(new Glyph(5, MUTED));
                    arrow.setBorder(null);
                    arrow.setContentAreaFilled(false);
                    arrow.setForeground(MUTED);
                    return arrow;
                }
            });
            box.setBorder(BorderFactory.createEmptyBorder(0,8,0,0));
        }
        genre.addActionListener(e -> filter());
        stockFilter.addActionListener(e -> filter());
        choices.add(genre);
        choices.add(stockFilter);
        JButton clear = new SoftButton("Изчисти филтрите");
        clear.addActionListener(e -> resetFilters());
        choices.add(clear);
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { filter(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { filter(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { filter(); }
        });
        JButton add = new SoftButton("+  Добави игра"), refresh = new SoftButton("Обнови");
        add.addActionListener(e -> form(false));
        edit.addActionListener(e -> form(true));
        remove.addActionListener(e -> delete());
        refresh.addActionListener(e -> reload());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 0));
        actions.setOpaque(false);
        for (JButton b : new JButton[]{add, edit, remove, refresh, clear}) {
            b.setBackground(b == add ? PURPLE : Color.WHITE);
            b.setForeground(b == add ? Color.WHITE : b == remove ? new Color(0xAD2345) : INK);
            b.setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            if (b != clear && b != add) actions.add(b);
        }
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.add(actions);
        footer.add(add,BorderLayout.EAST);
        body.add(footer, BorderLayout.SOUTH);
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
        JMenuItem about = new JMenuItem("За проекта");
        about.setMaximumSize(about.getPreferredSize());
        about.addActionListener(e -> JOptionPane.showMessageDialog(this,
                new String[]{"GameStore — управление на каталог и наличности на видеоигри",
                        "Мартин Емилов Илиев", "Факултетен номер 24180037", "Група 1971"},
                "За проекта", JOptionPane.PLAIN_MESSAGE));
        bar.add(about);
        bar.setBorder(BorderFactory.createEmptyBorder(0,18,0,0));
        bar.setBackground(PAPER);
        setJMenuBar(bar);
        table.setComponentPopupMenu(popup);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(new Color(0xDCE2EF)));
        JPanel grid = new Surface(new BorderLayout(), Color.WHITE);
        grid.setBorder(BorderFactory.createEmptyBorder(9,9,9,9));
        scroll.setBorder(BorderFactory.createEmptyBorder());
        grid.add(scroll);
        body.add(grid);
        setMinimumSize(new Dimension(940, 545));
        setSize(1080, 710);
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
            panel.add(new JLabel(i == 2 ? "Цена (€)" : HEAD[i+1]));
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
            UIManager.put("MenuBar.gradient", null);
            UIManager.put("Panel.background", PAPER);
            UIManager.put("OptionPane.background", PAPER);
            UIManager.put("Label.foreground", INK);
            UIManager.put("Button.background", Color.WHITE);
            UIManager.put("Button.foreground", INK);
            UIManager.put("Button.border", BorderFactory.createEmptyBorder(9, 15, 9, 15));
            UIManager.put("TextField.border", BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(0xD6DAEC)), BorderFactory.createEmptyBorder(7,9,7,9)));
            UIManager.put("Button.select", new Color(0xA8A1EA));
            JTextField port = new JTextField(System.getenv().getOrDefault("GAMESTORE_PORT", "1433"));

            JPanel welcome = new Landscape();
            welcome.setPreferredSize(new Dimension(430,76));
            welcome.setBorder(BorderFactory.createEmptyBorder(10,20,10,20));
            JLabel logo = new JLabel("GameStore");
            logo.setFont(new Font("Segoe UI",Font.BOLD,24));
            logo.setForeground(Color.WHITE);
            welcome.add(logo);
            Object[] fields = {welcome, " ", "Локален SQL Server  •  TCP порт", port,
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

// Reusable Swing components drawn with Java2D.
class Surface extends JPanel {
    Surface(LayoutManager layout, Color color) {
        super(layout);
        setBackground(color);
        setOpaque(false);
    }
    static Graphics2D smooth(Graphics graphics) {
        Graphics2D g = (Graphics2D)graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        return g;
    }
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = smooth(graphics);
        g.setColor(getBackground());
        g.fillRoundRect(0,0,getWidth(),getHeight(),24,24);
        g.dispose();
    }
}

class Landscape extends Surface {
    Landscape() { super(new BorderLayout(22,0), new Color(0x191B42)); }

    protected void paintComponent(Graphics graphics) {
        Graphics2D g = smooth(graphics);
        int w=getWidth(), h=getHeight();
        g.clip(new java.awt.geom.RoundRectangle2D.Double(0,0,w,h,28,28));
        g.scale(w/1000.0,h/100.0);
        g.setPaint(new GradientPaint(350,0,new Color(0x191B42),695,100,new Color(0x8855E3),true));
        g.fillRect(0,0,1000,100);
        g.setPaint(new GradientPaint(0,0,new Color(0x1B1A47),470,0,new Color(0x191B42,true)));
        g.fillRect(0,0,1000,100);
        g.setColor(new Color(0xE2D9FF));
        for(int i=0;i<34;i++) g.fillOval(415+i*73%410,6+i*19%50,i%3+1,i%3+1);
        g.setPaint(new GradientPaint(0,14,new Color(0xFFE6A5),0,86,new Color(0xFF799C)));
        g.fillOval(631,14,86,86);
        g.setColor(new Color(0x6145B6));
        g.fillPolygon(new int[]{380,482,518,559,611,634,674,743,790,842,913},
                new int[]{100,45,57,38,64,57,72,29,60,45,100},11);
        g.setColor(new Color(0x383375));
        g.fillPolygon(new int[]{300,460,491,563,605,667,729,768,801,910,1000,1000},
                new int[]{100,54,67,48,75,92,62,70,42,82,66,100},12);
        g.setColor(new Color(0x1B204F)); g.fillPolygon(new int[]{315,400,426},new int[]{100,72,100},3);
        for (int i=0;i<74;i++) {
            int x=375+i*9, y=(int)(85+14*Math.cos((x-655)/72.0));
            int size=6+(i*17)%19;
            g.fillPolygon(new int[]{x-9,x,x+9},new int[]{y,y-size,y},3);
            g.fillRect(x-6,y,13,35);
        }
        g.setColor(new Color(0x1B1C4E));
        if (w > 700) { g.scale(1000.0/w,1); g.fillRoundRect(w-151,28,139,44,44,44); }
        g.dispose();
    }
}

class SoftButton extends JButton {
    SoftButton(String text) {
        super(text);
        setContentAreaFilled(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
    }
    protected void paintComponent(Graphics graphics) {
        Graphics2D g=Surface.smooth(graphics);
        Color base=getBackground();
        g.setColor(getModel().isPressed() ? base.darker() : base);
        g.fillRoundRect(0,0,getWidth(),getHeight(),18,18);
        if (hasFocus() || getModel().isRollover()) {
            g.setColor(new Color(0x917AFC));
            g.drawRoundRect(1,1,getWidth()-3,getHeight()-3,17,17);
        }
        g.dispose();
        super.paintComponent(graphics);
    }
}

record Glyph(int type, Color color) implements Icon {
    public int getIconWidth() { return type >= 4 ? 20 : type == 3 ? 32 : 42; }
    public int getIconHeight() { return getIconWidth(); }
    public void paintIcon(Component c, Graphics graphics, int x, int y) {
        Graphics2D g=Surface.smooth(graphics);
        int size=getIconWidth();
        g.translate(x,y);
        g.setColor(new Color(color.getRed(),color.getGreen(),color.getBlue(),29));
        if(type<4) g.fillRoundRect(0,0,size,size,15,15);
        g.translate(size/2,size/2);
        g.setColor(color);
        g.setStroke(new BasicStroke(2,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        switch(type) {
            case 0 -> {
                for(int i=-9;i<=2;i+=11) for(int j=-9;j<=2;j+=11) g.drawRoundRect(i,j,7,7,3,3);
            }
            case 1 -> {
                g.drawPolygon(new int[]{-10,0,10,10,0,-10},new int[]{-5,-10,-5,5,10,5},6);
                g.drawLine(-10,-5,0,0); g.drawLine(10,-5,0,0); g.drawLine(0,0,0,10);
            }
            case 2 -> {
                g.setFont(new Font("Segoe UI",Font.BOLD,22));
                g.drawString("€",-7,8);
            }
            case 3 -> {
                g.fillRoundRect(-11,-7,22,14,11,11);
                g.setColor(Color.WHITE);
                g.drawLine(-7,0,-3,0); g.drawLine(-5,-2,-5,2);
                g.fillOval(3,0,3,3); g.fillOval(6,-3,3,3);
            }
            case 5 -> {g.drawLine(-4,-2,0,2); g.drawLine(0,2,4,-2);}
            case 4 -> {g.drawOval(-8,-8,12,12); g.drawLine(3,3,8,8);}
        }
        g.dispose();
    }
}



