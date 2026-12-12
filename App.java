import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.regex.Pattern;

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
    private final JTextField search = new JTextField(22);
    private final JLabel status = new JLabel();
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
        JLabel title = new JLabel("GameStore   /   Каталог");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 25f));
        title.setForeground(new Color(28, 48, 85));
        top.add(title);
        top.add(new JLabel(catalog instanceof SqlCatalog ? "SQL Server" : "Демо  •  локален файл"), BorderLayout.EAST);
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        tools.add(new JLabel("Търси"));
        tools.add(search);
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
        for (JButton b : new JButton[]{add, edit, remove, refresh}) tools.add(b);
        top.add(tools, BorderLayout.SOUTH);
        body.add(top, BorderLayout.NORTH);
        table.setRowHeight(34);
        table.setRowSorter(sorter);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setSelectionBackground(new Color(206, 232, 247));
        table.setSelectionForeground(Color.BLACK);
        table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(1).setPreferredWidth(230);
        table.getColumnModel().getColumn(0).setMaxWidth(65);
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
        body.add(new JScrollPane(table));
        body.add(status, BorderLayout.SOUTH);
        setMinimumSize(new Dimension(850, 410));
        setSize(980, 470);
        setLocationRelativeTo(null);
        reload();
    }

    private void selection() {
        edit.setEnabled(table.getSelectedRow() >= 0);
        remove.setEnabled(edit.isEnabled());
    }

    private void filter() {
        sorter.setRowFilter(RowFilter.regexFilter("(?iu)" + Pattern.quote(search.getText().strip()), 1, 2));
        long count = 0;
        BigDecimal value = BigDecimal.ZERO;
        for (int i = 0; i < table.getRowCount(); i++) {
            int stock = (int)table.getValueAt(i, 4);
            count += stock;
            value = value.add(((BigDecimal)table.getValueAt(i, 3)).multiply(BigDecimal.valueOf(stock)));
        }
        status.setText("Показани игри  " + table.getRowCount() + " от " + model.getRowCount()
                + "      •      Бройки  " + count + "      •      Стойност  " + value.setScale(2) + " €");
        selection();
    }

    private void reload() {
        try {
            var games = catalog.all();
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
                search.setText("");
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
