package pt.contactos.carro;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Lê nomes e números de um ficheiro vCard 2.1, 3.0 ou 4.0. Contactos sem número ficam de fora. */
final class VCard {
  static List<Contacto> ler(byte[] dados) {
    List<Contacto> todos = new ArrayList<>();
    Contacto c = null;
    String fn = "", n = "", empresa = "";
    for (String linha : linhas(new String(dados, StandardCharsets.UTF_8))) {
      int dois = doisPontos(linha);
      if (dois < 0) continue;
      String cabeca = linha.substring(0, dois).toUpperCase(Locale.ROOT), valor = linha.substring(dois + 1);
      String chave = cabeca.split(";", 2)[0];
      chave = chave.substring(chave.lastIndexOf('.') + 1); // "item1.TEL"
      if (chave.equals("BEGIN")) { c = new Contacto(); fn = n = empresa = ""; continue; }
      if (c == null) continue;
      if (cabeca.contains("QUOTED-PRINTABLE")) valor = qp(valor, cabeca);
      switch (chave) {
        case "FN": fn = limpar(valor); break;
        case "ORG": empresa = limpar(valor.replaceAll(";+$", "").replaceAll("(?<!\\\\);", " ")); break;
        case "N": n = nome(valor); break;
        case "TEL":
          String num = limpar(valor);
          if (num.toLowerCase(Locale.ROOT).startsWith("tel:")) num = num.substring(4);
          if (!num.isEmpty() && !c.numeros.contains(num)) { c.numeros.add(num); c.tipos.add(tipo(cabeca)); }
          break;
        case "END":
          c.nome = !fn.isEmpty() ? fn : !n.isEmpty() ? n : empresa;
          if (!c.numeros.isEmpty()) { if (c.nome.isEmpty()) c.nome = c.numeros.get(0); todos.add(c); }
          c = null;
          break;
        default:
      }
    }
    return todos;
  }

  private static int tipo(String cabeca) {
    if (cabeca.contains("CELL") || cabeca.contains("IPHONE")) return Contacto.TELEMOVEL;
    if (cabeca.contains("HOME")) return Contacto.CASA;
    if (cabeca.contains("WORK")) return Contacto.TRABALHO;
    return Contacto.OUTRO;
  }

  /** N vem como apelido;próprio;outros;prefixo;sufixo. */
  private static String nome(String v) {
    String[] p = v.split("(?<!\\\\);", -1);
    StringBuilder s = new StringBuilder();
    for (int i : new int[] {3, 1, 2, 0, 4}) if (i < p.length && !limpar(p[i]).isEmpty()) s.append(s.length() > 0 ? " " : "").append(limpar(p[i]));
    return s.toString();
  }

  private static String limpar(String v) {
    StringBuilder s = new StringBuilder();
    for (int i = 0; i < v.length(); i++) {
      char ch = v.charAt(i);
      if (ch == '\\' && i + 1 < v.length()) { ch = v.charAt(++i); if (ch == 'n' || ch == 'N') ch = ' '; }
      s.append(ch);
    }
    return s.toString().trim();
  }

  /** Os dois pontos que separam o valor, sem contar os que estão entre aspas. */
  private static int doisPontos(String l) {
    boolean aspas = false;
    for (int i = 0; i < l.length(); i++) {
      if (l.charAt(i) == '"') aspas = !aspas;
      else if (l.charAt(i) == ':' && !aspas) return i;
    }
    return -1;
  }

  /** Junta as linhas partidas: por espaço no início (3.0) ou por "=" no fim (quoted-printable, 2.1). */
  private static List<String> linhas(String texto) {
    List<String> saida = new ArrayList<>();
    StringBuilder atual = null;
    boolean continua = false;
    for (String l : texto.split("\r\n|\n|\r")) {
      if (continua) { atual.setLength(atual.length() - 1); atual.append(l); }
      else if (atual != null && !l.isEmpty() && (l.charAt(0) == ' ' || l.charAt(0) == '\t')) atual.append(l, 1, l.length());
      else { if (atual != null) saida.add(atual.toString()); atual = new StringBuilder(l); }
      int d = atual.indexOf(":");
      continua = l.endsWith("=") && d > 0 && atual.substring(0, d).toUpperCase(Locale.ROOT).contains("QUOTED-PRINTABLE");
    }
    if (atual != null) saida.add(atual.toString());
    return saida;
  }

  private static String qp(String v, String cabeca) {
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    for (int i = 0; i < v.length(); i++) {
      char ch = v.charAt(i);
      if (ch == '=' && i + 2 < v.length() && Character.digit(v.charAt(i + 1), 16) >= 0 && Character.digit(v.charAt(i + 2), 16) >= 0) {
        b.write(Integer.parseInt(v.substring(i + 1, i + 3), 16)); i += 2;
      } else { byte[] x = String.valueOf(ch).getBytes(StandardCharsets.UTF_8); b.write(x, 0, x.length); }
    }
    return new String(b.toByteArray(), cabeca.contains("ISO-8859-1") ? Charset.forName("ISO-8859-1") : StandardCharsets.UTF_8);
  }
}
