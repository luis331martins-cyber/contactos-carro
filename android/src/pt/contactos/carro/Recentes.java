package pt.contactos.carro;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** As chamadas recentes do iPhone, que o rádio recebe por Bluetooth. Ele não guarda a hora: a ordem é a do rádio, dentro de cada tipo. */
final class Recentes {
  static final int FEITAS = 1, RECEBIDAS = 2, PERDIDAS = 3;

  /** Cada linha: nome, número, quantas seguidas. null se o iPhone não estiver ligado ou o rádio não deixar ler. */
  static List<String[]> ler(Context c, int tipo) {
    String e = ServicoDoRadio.texto("state.bt.remote_addr").toUpperCase(Locale.ROOT);
    if (e.isEmpty()) return null;
    List<String[]> l = new ArrayList<>();
    try (Cursor q = c.getContentResolver().query(Uri.parse("content://carbt/calllog").buildUpon().appendEncodedPath(e).build(), new String[] {"_id", "_name", "_phone", "_type"}, "_type=" + tipo, null, null)) {
      if (q == null) return null;
      Map<String, String> nomes = new HashMap<>();
      try { for (String[] x : new Agenda(c.getContentResolver()).lista()) if (!nomes.containsKey(Juntar.num(x[1]))) nomes.put(Juntar.num(x[1]), x[0]); } catch (RuntimeException x) { /* ficam os nomes do rádio */ }
      while (q.moveToNext()) {
        if (q.getInt(3) != tipo) continue;
        String nome = q.getString(1) == null ? "" : q.getString(1).trim(), numero = q.getString(2) == null ? "" : q.getString(2).trim();
        boolean ha = numero.matches(".*[0-9].*");
        String meu = ha ? nomes.get(Juntar.num(numero)) : null;
        if (meu != null) nome = meu; else if (nome.isEmpty()) nome = ha ? Principal.mostrar(numero) : "Número privado";
        String[] a = l.isEmpty() ? null : l.get(l.size() - 1);
        if (a != null && (ha ? Juntar.num(a[1]).equals(Juntar.num(numero)) : a[1].isEmpty() && a[0].equals(nome))) a[2] = String.valueOf(Integer.parseInt(a[2]) + 1);
        else l.add(new String[] {nome, ha ? numero : "", "1"});
      }
      return l;
    } catch (RuntimeException x) { return null; }
  }
}
