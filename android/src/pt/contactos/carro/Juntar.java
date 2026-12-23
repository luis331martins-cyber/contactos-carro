package pt.contactos.carro;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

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

  /** todos: os números que o iPhone tem neste momento, com repetições (vazio se o atalho não os enviar). Com eles sai quem foi apagado e saem os repetidos. */
  static List<Contacto> juntar(List<Contacto> base, List<Contacto> novos, List<String> todos) {
    List<Contacto> r = new ArrayList<>(base);
    final Set<Contacto> recentes = Collections.newSetFromMap(new IdentityHashMap<>());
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
      if (c == null) { r.add(n); recentes.add(n); continue; }
      recentes.add(c);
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
    return acertar(r, recentes, todos);
  }

  private static List<Contacto> acertar(List<Contacto> r, final Set<Contacto> recentes, List<String> todos) {
    Map<String, Integer> quantos = new LinkedHashMap<>();
    for (String t : todos) { Integer q = quantos.get(num(t)); quantos.put(num(t), q == null ? 1 : q + 1); }
    Set<String> nossos = new HashSet<>();
    for (Contacto c : r) for (String x : c.numeros) nossos.add(num(x));
    // uma lista muito mais curta do que a nossa veio incompleta: não se apaga nada
    if (todos.isEmpty() || quantos.size() < .9 * nossos.size()) return r;
    Map<String, List<Contacto>> donos = new HashMap<>();
    for (Contacto c : r) {
      for (int i = c.numeros.size() - 1; i >= 0; i--) if (!quantos.containsKey(num(c.numeros.get(i)))) { c.numeros.remove(i); c.tipos.remove(i); }
      for (String x : c.numeros) {
        List<Contacto> d = donos.get(num(x));
        if (d == null) donos.put(num(x), d = new ArrayList<>());
        if (d.isEmpty() || d.get(d.size() - 1) != c) d.add(c);
      }
    }
    // o mesmo número em mais pessoas do que no iPhone: ficam as recentes e, depois, as de nome mais completo
    for (Map.Entry<String, List<Contacto>> e : donos.entrySet()) {
      List<Contacto> d = e.getValue();
      int n = quantos.get(e.getKey());
      if (d.size() <= n) continue;
      Collections.sort(d, (a, b) -> recentes.contains(a) != recentes.contains(b) ? (recentes.contains(a) ? -1 : 1) : palavras(b.nome).size() - palavras(a.nome).size());
      for (Contacto c : d.subList(n, d.size()))
        for (int i = c.numeros.size() - 1; i >= 0; i--) if (num(c.numeros.get(i)).equals(e.getKey())) { c.numeros.remove(i); c.tipos.remove(i); }
    }
    List<Contacto> f = new ArrayList<>();
    for (Contacto c : r) if (!c.numeros.isEmpty()) f.add(c);
    return f;
  }
}
