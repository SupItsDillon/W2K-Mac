package local.blackbox;
import java.util.*;
import javax.swing.table.AbstractTableModel;
final class Snapshot extends AbstractTableModel {
 private final String[] columns;
 private List<String[]> data=List.of();
 Snapshot(String[] columns){this.columns=columns;}
 public String getColumnName(int c){return columns[c];}
 public int getColumnCount(){return columns.length;}
 public int getRowCount(){return data.size();}
 public Class<?> getColumnClass(int c){return String.class;}
 public String getValueAt(int row,int col){var a=data.get(row);return col<a.length?a[col]:"";}
 void replace(List<String[]> next){data=next;fireTableDataChanged();}
}
