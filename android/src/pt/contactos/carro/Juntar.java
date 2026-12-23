package pt.contactos.carro;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Junta os contactos recentes (do atalho) à lista completa (do ficheiro). Igual a docs/app/juntar.js.
    Só mexe num contacto da lista quando partilham um número e o nome bate certo; na dúvida acrescenta, para nunca perder ninguém. */
final class Juntar {
  static List<String> palavras(String n) {
    List<String> r = new ArrayList<>(Arrays.asList(Normalizer.normalize(n, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")));
    r.remove("");
    return r;
  }

  static String num(String n) {
    String d = n.replaceAll("[^0-9]", "");
    return d.length() > 9 ? d.substring(d.length() - 9) : d.isEmpty() ? n : d;
  }

  static List<Contacto> juntar(List<Contacto> base, List<Contacto> novos) {
    List<Contacto> r = new ArrayList<>(base);
    for (Contacto n : novos) {
      List<String> chaves = new ArrayList<>(), p = palavras(n.nome);
      for (String x : n.numeros) chaves.add(num(x));
      boolean semNome = n.nome.equals(n.numeros.get(0)), igual = false;
      Contacto c = null;
      for (Contacto y : r) {
        List<String> q = palavras(y.nome);
        boolean partilha = false;
        for (String x : y.numeros) partilha |= chaves.contains(num(x));
        if (!partilha || !(semNome || q.containsAll(p) || p.containsAll(q))) continue;
        if (q.equals(p) && !igual) { c = y; igual = true; } else if (c == null) c = y;
      }
      if (c == null) { r.add(n); continue; }
      if (!semNome && p.containsAll(palavras(c.nome))) c.nome = n.nome;
      List<Integer> tipos = new ArrayList<>();
      for (int i = 0; i < n.numeros.size(); i++) {
        int t = n.tipos.get(i);
        for (int k = 0; k < c.numeros.size(); k++) if (num(c.numeros.get(k)).equals(chaves.get(i))) { t = c.tipos.get(k); break; }
        tipos.add(t);
      }
      c.numeros.clear(); c.numeros.addAll(n.numeros);
      c.tipos.clear(); c.tipos.addAll(tipos);
    }
    return r;
  }
}
