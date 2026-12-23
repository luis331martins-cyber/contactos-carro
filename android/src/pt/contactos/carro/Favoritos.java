package pt.contactos.carro;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

/** Favoritos por ordem de entrada, guardados à parte dos contactos para não se perderem quando estes são substituídos. */
final class Favoritos {
  private final SharedPreferences p;
  final List<String[]> lista = new ArrayList<>(); // {nome, número}
  private Runnable aoMudar = () -> { };

  Favoritos(SharedPreferences p) { this.p = p; ler(); }
  /** Avisa quando mudam aqui, para seguirem para a conta. */
  void aoMudar(Runnable r) { aoMudar = r; }

  /** Outra vez do que está guardado: a conta pode ter trazido os do iPhone. */
  void ler() {
    lista.clear();
    for (String l : p.getString("favoritos", "").split("\n")) { String[] c = l.split("\t"); if (c.length == 2) lista.add(c); }
  }

  private int onde(String[] c) {
    for (int i = 0; i < lista.size(); i++) if (lista.get(i)[0].equals(limpo(c[0])) && Juntar.num(lista.get(i)[1]).equals(Juntar.num(c[1]))) return i;
    return -1;
  }
  boolean tem(String[] c) { return onde(c) >= 0; }

  void trocar(String[] c) {
    int i = onde(c);
    if (i >= 0) lista.remove(i); else lista.add(new String[] {limpo(c[0]), limpo(c[1])});
    guardar();
  }

  /** Se um favorito mudou de número no iPhone, acompanha-o, desde que não haja dúvida sobre qual é o novo. */
  void acompanhar(List<String[]> contactos) {
    boolean mudou = false;
    for (String[] f : lista) {
      String unico = null;
      int n = 0;
      boolean igual = false;
      for (String[] c : contactos) if (limpo(c[0]).equals(f[0])) { n++; unico = limpo(c[1]); igual |= Juntar.num(unico).equals(Juntar.num(f[1])); }
      if (!igual && n == 1) { f[1] = unico; mudou = true; }
    }
    if (mudou) guardar();
  }

  private void guardar() {
    StringBuilder s = new StringBuilder();
    for (String[] c : lista) s.append(c[0]).append('\t').append(c[1]).append('\n');
    p.edit().putString("favoritos", s.toString()).putBoolean("pendente", true).apply();
    aoMudar.run();
  }
  private static String limpo(String s) { return s.replaceAll("[\t\n]", " "); }
}
