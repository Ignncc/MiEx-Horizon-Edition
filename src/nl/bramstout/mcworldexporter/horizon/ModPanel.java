package nl.bramstout.mcworldexporter.horizon;

import nl.bramstout.mcworldexporter.parallel.BackgroundThread;
import nl.bramstout.mcworldexporter.ui.MainWindow;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.*;
import static nl.bramstout.mcworldexporter.horizon.Hmod.Kind.*;

/** Session-local static inventories. All archive and world IO runs off the Swing event thread. */
public final class ModPanel extends JPanel {
    private static final int MAX_MODS = 64;
    private final List<Row> rows = new ArrayList<>();
    private final ModTable model = new ModTable();
    private final JTable table = new JTable(model);
    private final JTextArea details = new JTextArea();
    private final JLabel status = new JLabel("Drop .hmod files here or choose Import mods.");
    private final JButton add = button("Import mods"), reload = button("Reload"), remove = button("Remove"),
            check = button("Check world");
    private final JProgressBar busy = new JProgressBar();
    private final JTextField filter = new JTextField(18);
    private final JLabel preview = new JLabel("",SwingConstants.CENTER);
    private final JLabel summary = new JLabel("No mods loaded");
    private final List<String> messages = new ArrayList<>();
    private final JButton apply = button("Disable Horizon packs");
    private final MainWindow main;
    private boolean scanning;
    private List<String> conflicts = List.of();

    private static final class Row {
        final Path file;
        final Hmod mod;
        final String problem;
        boolean active;
        Row(Path file, Hmod mod, String problem, boolean active) {
            this.file=file; this.mod=mod; this.problem=problem; this.active=active && mod!=null;
        }
    }
    private static JButton button(String label) {
        JButton b = new JButton(label);
        b.setPreferredSize(new Dimension(Math.max(88,b.getPreferredSize().width+20),31));
        return b;
    }

    public ModPanel() { this(null); }

    private ModPanel(MainWindow main) {
        super(new BorderLayout(0,12));
        this.main = main;
        setBorder(new EmptyBorder(18,20,16,20));
        setPreferredSize(new Dimension(920,575));
        JPanel head = new JPanel(new BorderLayout(8,8));
        JLabel title = new JLabel("Horizon Mods");
        title.setFont(title.getFont().deriveFont(Font.BOLD,21f));
        head.add(title,BorderLayout.WEST);
        var actions = new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));
        (main == null ? add : apply).putClientProperty("horizon.primary",Boolean.TRUE);
        actions.add(check); actions.add(reload); actions.add(remove); actions.add(add);
        head.add(actions,BorderLayout.EAST);
        head.add(new JLabel(main == null
                ? "Static inventory. Open the main MiEx window to apply block resources."
                : "After changing the list, click Apply to MiEx. Only static blockstates, models and PNGs are loaded."),
                BorderLayout.SOUTH);
        add(head,BorderLayout.NORTH);

        table.setRowHeight(32);
        table.setShowVerticalLines(false);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setIntercellSpacing(new Dimension(6,1));
        table.getTableHeader().setReorderingAllowed(false);
        int[] widths = {60,200,118,75,75,80,80,160};
        for (int i=0;i<widths.length;i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        var renderer = new DefaultTableCellRenderer();
        renderer.putClientProperty("html.disable",Boolean.TRUE);
        table.setDefaultRenderer(String.class,renderer);
        var numeric = new DefaultTableCellRenderer();
        numeric.setHorizontalAlignment(SwingConstants.CENTER);
        table.setDefaultRenderer(Integer.class,numeric);
        table.getTableHeader().setPreferredSize(new Dimension(848,29));
        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) inspect(); });
        var top = new JScrollPane(table);
        top.setColumnHeaderView(table.getTableHeader());
        top.setMinimumSize(new Dimension(360,100));
        var info = new JPanel(new BorderLayout(8,8));
        var infoHead = new JPanel(new BorderLayout(8,0));
        infoHead.add(summary,BorderLayout.WEST);
        var search = new JPanel(new FlowLayout(FlowLayout.RIGHT,5,0));
        search.add(new JLabel("Filter IDs")); search.add(filter);
        infoHead.add(search,BorderLayout.EAST);
        info.add(infoHead, BorderLayout.NORTH);
        details.setEditable(false);
        details.setFont(new Font(Font.MONOSPACED,Font.PLAIN,12));
        details.setMargin(new Insets(10,12,10,12));
        var scroll = new JScrollPane(details);
        info.add(scroll, BorderLayout.CENTER);
        preview.putClientProperty("html.disable",Boolean.TRUE);
        preview.setPreferredSize(new Dimension(126,110));
        preview.setVerticalTextPosition(SwingConstants.BOTTOM);
        preview.setHorizontalTextPosition(SwingConstants.CENTER);
        preview.setIconTextGap(12);
        preview.setText("First texture");
        info.add(preview,BorderLayout.EAST);
        info.setMinimumSize(new Dimension(360,100));
        var split = new JSplitPane(JSplitPane.VERTICAL_SPLIT,top,info);
        split.setResizeWeight(.45);
        split.setDividerLocation(185);
        split.setBorder(null);
        add(split,BorderLayout.CENTER);
        var foot = new JPanel(new BorderLayout(10,0));
        foot.add(status, BorderLayout.CENTER);
        busy.setVisible(false);
        var controls = new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));
        controls.add(busy);
        if (main != null) {
            controls.add(apply);
            apply.addActionListener(e -> applySelection());
        }
        foot.add(controls,BorderLayout.EAST);
        add(foot,BorderLayout.SOUTH);
        var drop = new TransferHandler() {
            public boolean canImport(TransferSupport s) {
                return !scanning && s.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
            }
            public boolean importData(TransferSupport s) {
                if (!canImport(s)) return false;
                try {
                    List<?> files = (List<?>)s.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    importFiles(files.stream().filter(File.class::isInstance).map(f->((File)f).toPath()).toList());
                    return true;
                } catch (Exception e) { status.setText("Drop failed: "+e.getMessage()); return false; }
            }
        };
        for (var c : List.of(this,table,details,top,scroll)) c.setTransferHandler(drop);
        add.addActionListener(e -> {
            JFileChooser pick = new JFileChooser();
            pick.setMultiSelectionEnabled(true);
            pick.setFileFilter(new FileNameExtensionFilter("Horizon mods (*.hmod)","hmod"));
            if (pick.showOpenDialog(this)==JFileChooser.APPROVE_OPTION)
                importFiles(Arrays.stream(pick.getSelectedFiles()).map(File::toPath).toList());
        });
        reload.addActionListener(e -> importFiles(rows.stream().map(r->r.file).toList()));
        remove.addActionListener(e -> {
            int[] selected = table.getSelectedRows();
            for (int i=selected.length-1;i>=0;i--) rows.remove(selected[i]);
            messages.clear();
            refresh(0);
        });
        check.addActionListener(e -> {
            JFileChooser pick = new JFileChooser();
            pick.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (pick.showOpenDialog(this)==JFileChooser.APPROVE_OPTION) checkWorld(pick.getSelectedFile().toPath());
        });
        filter.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { inspect(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { inspect(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { inspect(); }
        });
        inspect();
    }

    public static JDialog dialog(JFrame owner) {
        MainWindow main = owner instanceof MainWindow m ? m : null;
        var d = new JDialog(owner,"Horizon Mods",main != null);
        d.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
        d.setContentPane(new ModPanel(main));
        d.pack();
        var area = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        d.setSize(Math.min(area.width-18, d.getWidth()),Math.min(area.height-18,d.getHeight()));
        d.setLocationRelativeTo(owner);
        d.getRootPane().registerKeyboardAction(e->d.dispatchEvent(new WindowEvent(d,WindowEvent.WINDOW_CLOSING)),KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        return d;
    }

    public void importFiles(List<Path> files) {
        if (scanning || files.isEmpty()) return;
        var todo = new LinkedHashSet<Path>();
        messages.clear();
        var old = new LinkedHashMap<Path,Row>();
        for (Row r : rows) old.put(r.file,r);
        int capacity = MAX_MODS-rows.size();
        for (Path raw : files) {
            Path path = raw.toAbsolutePath().normalize();
            if (!todo.add(path)) continue;
            if (!old.containsKey(path) && --capacity < 0) {
                todo.remove(path);
                messages.add("Limit of 64 mods per session. Some files were skipped.");
                break;
            }
        }
        setBusy(true,"Reading " + todo.size() + " file(s)…");
        new SwingWorker<List<Row>,Void>() {
            protected List<Row> doInBackground() {
                int resources = 0;
                for (Row row : old.values()) if (row.mod != null && !todo.contains(row.file))
                    resources += size(row.mod);
                for (Path path : todo) {
                    try {
                        Hmod mod = HmodScanner.scan(path);
                        if (resources + size(mod) > 80000) throw new IOException("Session inventory exceeds 80,000 IDs");
                        resources += size(mod);
                        Row previous = old.get(path);
                        old.put(path,new Row(path,mod,null,previous==null || previous.mod==null || previous.active));
                    } catch (IOException | RuntimeException e) {
                        old.put(path,new Row(path,null,Objects.toString(e.getMessage(),"Cannot read archive"),false));
                    }
                }
                return List.copyOf(old.values());
            }
            private int size(Hmod mod) { return mod.resources().values().stream().mapToInt(Set::size).sum(); }
            protected void done() {
                int selected = table.getSelectedRow();
                try {
                    List<Row> next = get();
                    rows.clear(); rows.addAll(next);
                } catch (InterruptedException | ExecutionException e) { messages.add("Import failed: "+e); }
                setBusy(false,"");
                refresh(Math.max(0,selected));
            }
        }.execute();
    }
    private void applySelection() {
        if (table.isEditing()) table.getCellEditor().stopCellEditing();
        if (scanning || !conflicts.isEmpty()) return;
        var selected = active();
        var dialog = (JDialog) SwingUtilities.getWindowAncestor(this);
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        messages.clear();
        setBusy(true,"Applying block resources…");
        BackgroundThread.runInBackground(() -> {
            String result;
            try {
                result = HorizonPack.apply(selected);
            } catch (Exception ex) {
                result = "Apply failed: " + Objects.toString(ex.getMessage(), ex.toString());
            }
            String message = result;
            SwingUtilities.invokeLater(() -> {
                dialog.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
                messages.add(message);
                setBusy(false,"");
                main.getResourcePackManager().syncWithResourcePacks();
            });
        });
    }

    private void checkWorld(Path root) {
        List<Hmod> snapshot = active();
        setBusy(true,"Reading level.dat…");
        new SwingWorker<String,Void>() {
            protected String doInBackground() throws Exception { return HorizonWorld.check(root,snapshot); }
            protected void done() {
                try {
                    String report = get();
                    messages.clear(); messages.add("WORLD   "+root.getFileName()+"\n"+report);
                } catch (Exception ex) { messages.clear(); messages.add("Cannot inspect level.dat: "+ex.getCause()); }
                setBusy(false,"");
                inspect();
            }
        }.execute();
    }
    private List<Hmod> active() { return rows.stream().filter(r->r.active).map(r->r.mod).toList(); }
    private void setBusy(boolean value,String label) {
        scanning=value; busy.setVisible(value); busy.setIndeterminate(value);
        table.setEnabled(!value); check.setEnabled(!value); add.setEnabled(!value);
        status.setText(label); inspect();
    }
    private void refresh(int selected) {
        conflicts = Hmod.conflicts(active());
        model.fireTableDataChanged();
        if (!rows.isEmpty()) {
            int i = Math.min(rows.size()-1,selected);
            table.setRowSelectionInterval(i,i);
        }
        inspect();
    }
    private void inspect() {
        int n=table.getSelectedRow();
        preview.setVisible(false);
        preview.setIcon(null);
        apply.setEnabled(!scanning && conflicts.isEmpty() && (rows.isEmpty() || rows.stream().anyMatch(r->r.mod!=null)));
        apply.setText(active().isEmpty() ? "Disable Horizon packs" : "Apply to MiEx");
        reload.setEnabled(!scanning && !rows.isEmpty());
        remove.setEnabled(!scanning && n>=0);
        StringBuilder out = new StringBuilder();
        for (String m : messages) out.append(m).append("\n\n");
        for (String m : conflicts) out.append(m).append('\n');
        summary.setText(rows.isEmpty() ? "Get started" : "Resources and diagnostics");
        if (n>=0 && n<rows.size()) {
            Row row = rows.get(n);
            out.append(row.file.getFileName()).append("\n");
            if (row.problem!=null) out.append("Error: ").append(row.problem);
            else {
                Hmod mod = row.mod;
                if (mod.preview()!=null) {
                    preview.setIcon(new ImageIcon(mod.preview().image()));
                    preview.setToolTipText(mod.preview().id());
                    preview.setVisible(true);
                }
                out.append(mod.id()).append("   /   API ").append(mod.api()).append("   /   ")
                   .append(String.join(", ",mod.namespaces())).append("\n");
                for (String w : mod.warnings()) out.append("Warning: ").append(w).append('\n');
                String q=filter.getText().strip().toLowerCase(Locale.ROOT);
                for (var k : Hmod.Kind.values()) {
                    if (mod.count(k)==0) continue;
                    out.append("\n").append(k.label).append("  (").append(mod.count(k)).append(")\n");
                    int count=0;
                    for (String id : mod.ids(k)) if (id.contains(q)) {
                        if (count++>=400) { out.append("… Narrow the filter to see more.\n"); break; }
                        out.append("  ").append(id).append('\n');
                    }
                }
            }
        } else out.append("Import one or more .hmod files to view their static resources.\n")
                .append("Check world compares enabled mods with a world's saved metadata.\n")
                .append("Removing a mod from this list keeps the original file.");
        details.setText(out.toString()); details.setCaretPosition(0);
        status.setForeground(HorizonTheme.color(conflicts.isEmpty() && !rows.isEmpty() &&
            rows.stream().allMatch(r->r.mod!=null && r.mod.warnings().isEmpty()) ?
            HorizonTheme.SUCCESS : HorizonTheme.MUTED, UIManager.getColor("Label.foreground")));
        if (!scanning) status.setText(rows.isEmpty() ? "Drop .hmod files here or choose Import mods." :
                active().size()+" of "+rows.size()+" enabled    ·    "+conflicts.size()+" conflicts    ·    Session list");
    }
    private final class ModTable extends AbstractTableModel {
        private final String[] columns = {"Active","Mod","Version","Blocks","Models","Textures","Entities","Status"};
        public int getRowCount() { return rows.size(); }
        public int getColumnCount() { return columns.length; }
        public String getColumnName(int i) { return columns[i]; }
        public Class<?> getColumnClass(int i) { return i==0?Boolean.class:i>=3 && i<=6?Integer.class:String.class; }
        public boolean isCellEditable(int row,int col) { return !scanning && col==0 && rows.get(row).mod!=null; }
        public void setValueAt(Object value,int row,int col) {
            if (!isCellEditable(row,col)) return;
            rows.get(row).active=Boolean.TRUE.equals(value);
            messages.clear(); conflicts=Hmod.conflicts(active()); fireTableRowsUpdated(row,row); inspect();
        }
        public Object getValueAt(int i,int c) {
            var row=rows.get(i);
            Hmod m=row.mod;
            if (c==0) return row.active;
            if (m==null) return c==1?row.file.getFileName().toString():c==7?"Read error":null;
            return switch (c) {
                case 1 -> m.name(); case 2 -> m.version(); case 3 -> m.count(BLOCK);
                case 4 -> m.count(MODEL); case 5 -> m.count(TEXTURE); case 6 -> m.count(ENTITY);
                default -> !row.active ? "Disabled" : m.warnings().isEmpty() ? "Indexed" : m.warnings().size()+" warning(s)";
            };
        }
    }
}
