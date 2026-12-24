package pt.contactos.carro;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** A conta do Norteo: vai lá buscar os contactos que o iPhone enviou (households/RUMO…/files/contactos). Só grava os favoritos e o estudo do Bluetooth. */
final class Conta {
  static final class Erro extends Exception {
    final String codigo;
    final int estado;
    Erro(String c, int e) { super(c); codigo = c; estado = e; }
  }
  static final long INTERVALO = 60000;
  static String auth = "https://identitytoolkit.googleapis.com", token = "https://securetoken.googleapis.com", dados = "https://firestore.googleapis.com";
  // não é secreta: quem protege os dados são as regras do Firestore
  private static final String CHAVE = "AIzaSyDWHdg-oDKxajewRlQa1IYJrvVOhrxJeqs", SUFIXO = "@rumo-gps.invalid", RAIZ = "/v1/projects/casa-martins-a983d/databases/(default)/documents/";

  static SharedPreferences notas(Context c) { return c.getSharedPreferences("conta", Context.MODE_PRIVATE); }
  static String quem(Context c) { return notas(c).getString("nome", null); }
  static boolean recente(Context c) { long ha = System.currentTimeMillis() - notas(c).getLong("quando", 0); return ha >= 0 && ha < INTERVALO; }
  static void sair(Context c) { notas(c).edit().clear().commit(); locais(c).edit().remove("sincronizados").commit(); }
  private static SharedPreferences locais(Context c) { return c.getSharedPreferences("favoritos", Context.MODE_PRIVATE); }

  /** Aceita um e-mail ou só um nome, como no Norteo. */
  static String comoEmail(String q) {
    q = q.trim();
    return q.contains("@") ? q : Normalizer.normalize(q, Normalizer.Form.NFD).replaceAll("[\\u0300-\\u036f]", "").toLowerCase(Locale.ROOT).replaceAll("\\s+", ".") + SUFIXO;
  }

  static void entrar(Context c, String nome, String senha) throws Erro {
    try {
      JSONObject j = pedir(auth + "/v1/accounts:signInWithPassword?key=" + CHAVE, null, "application/json",
          new JSONObject().put("email", comoEmail(nome)).put("password", senha).put("returnSecureToken", true).toString());
      String codigo;
      try { codigo = campo(pedir(dados + RAIZ + "users/" + j.getString("localId"), j.getString("idToken"), null, null), "code"); }
      catch (Erro e) { if (e.estado != 404) throw e; throw new Erro("SEM_ESPACO", 404); }
      if (!codigo.startsWith("RUMO")) throw new Erro("CASA", 0);
      notas(c).edit().clear().putString("nome", comoEmail(nome).replace(SUFIXO, "")).putString("renovar", j.getString("refreshToken")).putString("codigo", codigo).commit();
      locais(c).edit().remove("sincronizados").commit();
    } catch (JSONException e) { throw new Erro("RESPOSTA", 0); }
  }

  /** Quantos contactos ficaram no rádio, ou -1 se a conta ainda não tem nenhuns. */
  static int atualizar(Context c) throws Erro {
    SharedPreferences n = notas(c);
    String renovar = n.getString("renovar", null), codigo = n.getString("codigo", null);
    if (renovar == null || codigo == null) throw new Erro("FORA", 0);
    List<Contacto> l = new ArrayList<>();
    try {
      JSONObject j = pedir(token + "/v1/token?key=" + CHAVE, null, "application/x-www-form-urlencoded", "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(renovar, "UTF-8"));
      n.edit().putString("renovar", j.getString("refresh_token")).apply();
      JSONObject d;
      try { d = pedir(dados + RAIZ + "households/" + codigo + "/files/contactos", j.getString("id_token"), null, null); }
      catch (Erro e) { if (e.estado == 404) return -1; throw e; }
      favoritos(c, d.getJSONObject("fields").has("favoritos") ? campo(d, "favoritos") : null, j.getString("id_token"), codigo);
      JSONArray a = d.getJSONObject("fields").has("contactos") ? new JSONArray(campo(d, "contactos")) : new JSONArray();
      for (int i = 0; i < a.length(); i++) {
        Contacto x = new Contacto();
        x.nome = a.getJSONArray(i).getString(0);
        JSONArray t = a.getJSONArray(i).getJSONArray(1);
        for (int k = 0; k < t.length(); k++) { x.numeros.add(t.getJSONArray(k).getString(0)); x.tipos.add(t.getJSONArray(k).getInt(1)); }
        if (!x.numeros.isEmpty()) l.add(x);
      }
      if (d.getJSONObject("fields").has("texto")) l = Juntar.juntar(l, doTexto(campo(d, "texto")), osTodos(campo(d, "texto")));
    } catch (JSONException | IOException e) { throw new Erro("RESPOSTA", 0); }
    if (l.isEmpty()) return -1;
    try { Leitura.guardar(c, l); } catch (Exception e) { throw new Erro("GRAVAR", 0); }
    // se entretanto alguém terminou a sessão, não a ressuscita
    if (codigo.equals(n.getString("codigo", null))) n.edit().putLong("quando", System.currentTimeMillis()).apply();
    return l.size();
  }

  /** Leva já para a conta os favoritos mudados no rádio. Se não der, seguem na próxima atualização. */
  static synchronized void enviarFavoritos(Context c) {
    String renovar = notas(c).getString("renovar", null), codigo = notas(c).getString("codigo", null);
    // antes da primeira atualização ainda não se sabe o que lá está
    if (renovar == null || codigo == null || !locais(c).getBoolean("sincronizados", false) || !locais(c).getBoolean("pendente", false)) return;
    try {
      JSONObject j = pedir(token + "/v1/token?key=" + CHAVE, null, "application/x-www-form-urlencoded", "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(renovar, "UTF-8"));
      gravarFavoritos(c, locais(c).getString("favoritos", ""), j.getString("id_token"), codigo);
    } catch (Erro | JSONException | IOException e) { /* continuam pendentes */ }
  }

  /** Junta na primeira vez; depois manda quem mudou por último. */
  private static void favoritos(Context c, String daConta, String bilhete, String codigo) throws JSONException {
    SharedPreferences p = locais(c);
    String daqui = p.getString("favoritos", ""), la = daConta == null ? "" : paraLinhas(daConta), fica;
    if (!p.getBoolean("sincronizados", false)) {
      StringBuilder s = new StringBuilder(la);
      for (String x : daqui.split("\n")) if (!x.isEmpty() && !("\n" + la).contains("\n" + x + "\n")) s.append(x).append('\n');
      fica = s.toString();
    } else fica = daConta == null || p.getBoolean("pendente", false) ? daqui : la;
    // se entretanto alguém tocou numa estrela, fica para a próxima
    if (!daqui.equals(p.getString("favoritos", ""))) return;
    p.edit().putString("favoritos", fica).putBoolean("sincronizados", true).putBoolean("pendente", !fica.equals(la)).commit();
    if (!fica.equals(la)) try { gravarFavoritos(c, fica, bilhete, codigo); } catch (Erro e) { /* continuam pendentes */ }
  }

  static int PEDACO = 600000; // um documento do Firestore não passa de 1 MB
  private static final int MAXIMO = 60000000;

  /**
   * Põe o ficheiro do estudo na conta, para se descarregar no iPhone: files/estudo-0, estudo-1… e, só no fim, files/estudo.
   * Cada envio tem um número, para o iPhone nunca juntar pedaços de envios diferentes.
   */
  static void enviarEstudo(Context c, File f, Estudo.Progresso ver) throws Erro {
    String renovar = notas(c).getString("renovar", null), codigo = notas(c).getString("codigo", null);
    if (renovar == null || codigo == null) throw new Erro("FORA", 0);
    if (f.length() > MAXIMO) throw new Erro("GRANDE", 0);
    try (DataInputStream i = new DataInputStream(new FileInputStream(f))) {
      JSONObject j = pedir(token + "/v1/token?key=" + CHAVE, null, "application/x-www-form-urlencoded", "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(renovar, "UTF-8"));
      notas(c).edit().putString("renovar", j.getString("refresh_token")).apply();
      String bilhete = j.getString("id_token"), envio = String.valueOf(System.currentTimeMillis()), onde = "households/" + codigo + "/files/";
      int antigos = 0;
      try { antigos = pedir(dados + RAIZ + onde + "estudo", bilhete, null, null).getJSONObject("fields").getJSONObject("partes").getInt("integerValue"); }
      catch (Erro e) { if (e.estado != 404) throw e; }
      long falta = f.length(), total = falta;
      int n = 0;
      for (; falta > 0; n++) {
        ver.passo((total - falta) * 100 / total + "%");
        byte[] b = new byte[(int) Math.min(PEDACO, falta)];
        i.readFully(b);
        falta -= b.length;
        gravar(bilhete, onde, "estudo-" + n, new JSONObject().put("envio", texto(envio)).put("dados", new JSONObject().put("bytesValue", Base64.encodeToString(b, Base64.NO_WRAP))));
      }
      gravar(bilhete, onde, "estudo", new JSONObject().put("envio", texto(envio)).put("partes", new JSONObject().put("integerValue", String.valueOf(n))).put("tamanho", new JSONObject().put("integerValue", String.valueOf(total))));
      if (antigos > n) {
        JSONArray w = new JSONArray();
        for (int k = n; k < antigos; k++) w.put(new JSONObject().put("delete", RAIZ.substring(4) + onde + "estudo-" + k));
        try { escrever(bilhete, w); } catch (Erro e) { /* só ocupam espaço */ }
      }
    } catch (IOException | JSONException e) { throw new Erro("RESPOSTA", 0); }
  }

  static void enviarRelatorio(Context c, String t) throws Erro {
    String renovar = notas(c).getString("renovar", null), codigo = notas(c).getString("codigo", null);
    if (renovar == null || codigo == null) throw new Erro("FORA", 0);
    try {
      JSONObject j = pedir(token + "/v1/token?key=" + CHAVE, null, "application/x-www-form-urlencoded", "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(renovar, "UTF-8"));
      gravar(j.getString("id_token"), "households/" + codigo + "/files/", "relatorio", new JSONObject().put("texto", texto(t)));
    } catch (IOException | JSONException e) { throw new Erro("RESPOSTA", 0); }
  }

  private static JSONObject texto(String s) throws JSONException { return new JSONObject().put("stringValue", s); }

  /** No carro a rede falha muito: tenta três vezes cada pedaço. */
  private static void gravar(String bilhete, String onde, String id, JSONObject campos) throws Erro, JSONException {
    JSONArray w = new JSONArray().put(new JSONObject().put("update", new JSONObject().put("name", RAIZ.substring(4) + onde + id).put("fields", campos.put("id", texto(id)))));
    for (int vez = 1; ; vez++) {
      try { escrever(bilhete, w); return; }
      catch (Erro e) { if (vez == 3 || e.estado != 0 && e.estado < 500) throw e; }
      try { Thread.sleep(2000 * vez); } catch (InterruptedException e) { throw new Erro("REDE", 0); }
    }
  }

  private static void escrever(String bilhete, JSONArray w) throws Erro, JSONException {
    pedir(dados + RAIZ.substring(0, RAIZ.length() - 1) + ":commit", bilhete, "application/json", new JSONObject().put("writes", w).toString());
  }

  private static String paraLinhas(String json) throws JSONException {
    JSONArray a = new JSONArray(json);
    StringBuilder s = new StringBuilder();
    for (int i = 0; i < a.length(); i++) s.append(a.getJSONArray(i).getString(0).replaceAll("[\t\n]", " ")).append('\t').append(a.getJSONArray(i).getString(1).replaceAll("[\t\n]", " ")).append('\n');
    return s.toString();
  }

  /** Só mexe no campo dos favoritos, e só se o documento já existir. */
  private static void gravarFavoritos(Context c, String linhas, String bilhete, String codigo) throws Erro, JSONException {
    JSONArray a = new JSONArray();
    for (String x : linhas.split("\n")) { String[] f = x.split("\t"); if (f.length == 2) a.put(new JSONArray().put(f[0]).put(f[1])); }
    JSONObject escrita = new JSONObject()
        .put("update", new JSONObject().put("name", RAIZ.substring(4) + "households/" + codigo + "/files/contactos").put("fields", new JSONObject().put("favoritos", new JSONObject().put("stringValue", a.toString()))))
        .put("updateMask", new JSONObject().put("fieldPaths", new JSONArray().put("favoritos"))).put("currentDocument", new JSONObject().put("exists", true));
    escrever(bilhete, new JSONArray().put(escrita));
    if (linhas.equals(locais(c).getString("favoritos", ""))) locais(c).edit().putBoolean("pendente", false).commit();
  }

  /** Antes do primeiro "@@" vêm os números todos do iPhone, um por linha. */
  static List<String> osTodos(String t) {
    List<String> l = new ArrayList<>();
    for (String x : ("\n" + t).split("\n@@", 2)[0].split("\r?\n")) if (x.matches(".*\\d.*")) l.add(x.trim());
    return l;
  }

  /** O atalho do iPhone envia texto: "@@Nome" e, por baixo, um número por linha. */
  static List<Contacto> doTexto(String t) {
    List<Contacto> l = new ArrayList<>();
    String[] p = ("\n" + t).split("\n@@");
    for (int i = 1; i < p.length; i++) {
      String[] q = p[i].split("\r?\n");
      Contacto x = new Contacto();
      for (int k = 1; k < q.length; k++) if (q[k].matches(".*\\d.*")) { x.numeros.add(q[k].trim()); x.tipos.add(2); }
      if (x.numeros.isEmpty()) continue;
      x.nome = q[0].trim().isEmpty() ? x.numeros.get(0) : q[0].trim();
      l.add(x);
    }
    return l;
  }

  private static String campo(JSONObject d, String k) throws JSONException { return d.getJSONObject("fields").getJSONObject(k).getString("stringValue"); }

  private static JSONObject pedir(String u, String bilhete, String tipo, String corpo) throws Erro {
    HttpURLConnection h = null;
    try {
      h = (HttpURLConnection) new URL(u).openConnection();
      h.setConnectTimeout(15000);
      h.setReadTimeout(25000);
      if (bilhete != null) h.setRequestProperty("Authorization", "Bearer " + bilhete);
      if (corpo != null) {
        h.setDoOutput(true);
        h.setRequestProperty("Content-Type", tipo);
        h.getOutputStream().write(corpo.getBytes(StandardCharsets.UTF_8));
      }
      int e = h.getResponseCode();
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      try (InputStream i = e < 400 ? h.getInputStream() : h.getErrorStream()) { byte[] x = new byte[8192]; for (int n; i != null && (n = i.read(x)) > 0; ) b.write(x, 0, n); }
      String t = new String(b.toByteArray(), StandardCharsets.UTF_8);
      if (e < 400) return new JSONObject(t);
      String m = String.valueOf(e);
      try { m = new JSONObject(t).getJSONObject("error").getString("message").split(" ")[0]; } catch (JSONException x) { /* fica o número */ }
      throw new Erro(m, e);
    } catch (IOException e) { throw new Erro("REDE", 0); }
    catch (JSONException e) { throw new Erro("RESPOSTA", 0); }
    finally { if (h != null) h.disconnect(); }
  }

  static String explicar(Erro e) {
    switch (e.codigo) {
      case "INVALID_LOGIN_CREDENTIALS": case "EMAIL_NOT_FOUND": case "INVALID_PASSWORD": case "INVALID_EMAIL": return "O nome ou a palavra-passe não estão certos.";
      case "TOO_MANY_ATTEMPTS_TRY_LATER": return "Demasiadas tentativas. Espera um pouco e tenta outra vez.";
      case "CASA": return "Essa conta é da app Casa Martins. Usa a do Norteo.";
      case "SEM_ESPACO": return "Entra primeiro com esta conta no iPhone e envia de lá os contactos.";
      case "REDE": return "O rádio está sem internet. Tenta outra vez quando tiver rede.";
      case "GRANDE": return "O ficheiro é grande demais para enviar pela conta.";
      case "GRAVAR": return "Os contactos chegaram, mas o rádio não os deixou gravar.";
      case "FORA": case "TOKEN_EXPIRED": case "INVALID_REFRESH_TOKEN": case "USER_DISABLED": case "USER_NOT_FOUND": return "A sessão acabou. Termina a sessão e entra outra vez.";
      default: return "Não deu (" + e.codigo + "). Tenta outra vez.";
    }
  }
}
