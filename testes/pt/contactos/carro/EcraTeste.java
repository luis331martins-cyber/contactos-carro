package pt.contactos.carro;

import static org.junit.Assert.*;
import android.app.AlertDialog;
import android.bluetooth.*;
import android.content.*;
import android.database.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Looper;
import android.os.ParcelUuid;
import android.provider.ContactsContract;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import org.robolectric.android.controller.ActivityController;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w1024dp-h600dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class EcraTeste {
  /** Agenda do Android em memória, só com o que a app usa. */
  public static class Falsa extends ContentProvider {
    static final Map<Long, ContentValues> raw = new TreeMap<>(); static final List<ContentValues> data = new ArrayList<>();
    static long id; static int falhaAos = -1;
    static void limpar() { raw.clear(); data.clear(); id = 0; falhaAos = -1; }
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri u) { return null; }
    @Override public synchronized Uri insert(Uri u, ContentValues v) {
      if (u.getPath().startsWith("/raw_contacts")) { if (raw.size() == falhaAos) throw new IllegalStateException("cheio"); raw.put(++id, new ContentValues(v)); return ContentUris.withAppendedId(u, id); }
      assertTrue(raw.containsKey(v.getAsLong("raw_contact_id"))); data.add(new ContentValues(v)); return ContentUris.withAppendedId(u, data.size());
    }
    @Override public synchronized int delete(Uri u, String s, String[] a) {
      int n = 0;
      for (Iterator<Map.Entry<Long, ContentValues>> i = raw.entrySet().iterator(); i.hasNext(); ) {
        Map.Entry<Long, ContentValues> e = i.next(); String o = e.getValue().getAsString("sourceid");
        if (o == null || !o.startsWith(a[0].replace("%", "")) || a.length > 1 && o.startsWith(a[1].replace("%", ""))) continue;
        final Long k = e.getKey(); i.remove(); n++; data.removeIf(d -> d.getAsLong("raw_contact_id").equals(k)); // a chave lê-se antes: remove() pode reutilizar o nó
      }
      return n;
    }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
    @Override public synchronized Cursor query(Uri u, String[] p, String s, String[] a, String o) {
      MatrixCursor c = new MatrixCursor(p);
      if (u.getPath().startsWith("/raw_contacts")) { for (ContentValues v : raw.values()) c.addRow(new Object[] {v.getAsString("account_type"), v.getAsString("sourceid")}); return c; }
      TreeMap<String, String> l = new TreeMap<>();
      for (ContentValues v : data) if (v.getAsString("mimetype").endsWith("phone_v2")) for (ContentValues n : data)
        if (n.getAsString("mimetype").endsWith("/name") && n.getAsLong("raw_contact_id").equals(v.getAsLong("raw_contact_id"))) l.put(n.getAsString("data1") + "|" + v.getAsString("data1"), "");
      for (String k : l.keySet()) c.addRow(k.split("\\|"));
      return c;
    }
  }

  ActivityController<Principal> c; Principal a;
  @Before public void antes() {
    Falsa.limpar();
    Robolectric.setupContentProvider(Falsa.class, ContactsContract.AUTHORITY);
    Shadows.shadowOf((android.app.Application) RuntimeEnvironment.getApplication()).grantPermissions("android.permission.READ_CONTACTS", "android.permission.WRITE_CONTACTS", "android.permission.BLUETOOTH_CONNECT");
  }
  @After public void depois() { if (c != null) c.destroy(); }
  @Before public void semInternet() { Versao.endereco = "http://127.0.0.1:1/"; }

  void abrir() throws Exception { c = Robolectric.buildActivity(Principal.class).setup(); a = c.get(); esperar(); }
  static void esperar() throws Exception { for (int i = 0; i < 12; i++) { Thread.sleep(50); Shadows.shadowOf(Looper.getMainLooper()).idle(); } }
  static List<View> vistas(View v) { List<View> l = new ArrayList<>(); l.add(v); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) l.addAll(vistas(((ViewGroup) v).getChildAt(i))); return l; }
  static TextView procurarTexto(View v, String s) { for (View x : vistas(v)) if (x instanceof TextView && ((TextView) x).getText().toString().equals(s)) return (TextView) x; return null; }
  void tocar(String s) throws Exception { for (View v : vistas(a.getWindow().getDecorView())) if (v instanceof Button && (((Button) v).getText().toString().equals(s) || s.contentEquals(v.getContentDescription() == null ? "" : v.getContentDescription()))) { assertTrue(v.performClick()); esperar(); return; } fail(s); }
  String ecra() { StringBuilder s = new StringBuilder(); for (View v : vistas(a.getWindow().getDecorView())) if (v instanceof TextView) s.append(((TextView) v).getText()).append("\n"); return s.toString(); }
  static String janela() { AlertDialog d = ShadowAlertDialog.getLatestAlertDialog(); return ((TextView) d.findViewById(android.R.id.message)).getText().toString(); }
  static void foto(View v, String nome) throws Exception {
    String pasta = System.getProperty("fotos"); if (pasta == null) return;
    Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888); v.draw(new Canvas(b));
    try (OutputStream o = new FileOutputStream(new File(pasta, nome + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
  }
  static List<Contacto> gente(int n, String nome) {
    StringBuilder s = new StringBuilder();
    for (int i = 0; i < n; i++) s.append("BEGIN:VCARD\nFN:").append(nome).append(' ').append(i).append("\nTEL;TYPE=CELL:91000").append(1000 + i).append("\nEND:VCARD\n");
    return VCard.ler(s.toString().getBytes(StandardCharsets.UTF_8));
  }

  @Test public void vazioEDiagnostico() throws Exception {
    abrir();
    assertTrue(ecra(), ecra().contains("estão vazios")); foto(a.getWindow().getDecorView(), "vazio");
    tocar("Diagnóstico");
    assertTrue(janela(), janela().contains("Vazios.")); foto(ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView(), "diagnostico");
  }

  @Test public void gravarSubstituirProcurar() throws Exception {
    ContentValues alheio = new ContentValues(); alheio.put("account_type", "com.google"); Falsa.raw.put(++Falsa.id, alheio);
    Agenda g = new Agenda(RuntimeEnvironment.getApplication().getContentResolver());
    g.substituir(gente(700, "Antigo")); Thread.sleep(5);
    assertEquals(701, Falsa.raw.size());
    Falsa.falhaAos = 1000;
    try { g.substituir(gente(700, "Falha")); fail(); } catch (Exception e) { /* esperado */ }
    assertEquals(700, g.lista().size()); assertTrue(g.lista().get(0)[0].startsWith("Antigo"));
    Falsa.falhaAos = -1; Thread.sleep(5);
    g.substituir(gente(650, "João"));
    assertEquals(650, g.lista().size()); assertEquals(651, Falsa.raw.size());
    assertEquals("{com.google=1, importados por esta app=650}", g.porConta().toString());
    abrir();
    assertTrue(ecra(), ecra().contains("650 números"));
    for (View v : vistas(a.getWindow().getDecorView())) if (v instanceof EditText) ((EditText) v).setText("joao 64");
    esperar();
    ListView l = null; for (View v : vistas(a.getWindow().getDecorView())) if (v instanceof ListView) l = (ListView) v;
    assertEquals(11, l.getAdapter().getCount()); foto(a.getWindow().getDecorView(), "lista");
    Shadows.shadowOf(l).performItemClick(0); esperar();
    assertNull(Shadows.shadowOf(a).getNextStartedActivity()); foto(ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView(), "ligar"); // nunca liga sem confirmar
    ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick(); esperar();
    Intent i = Shadows.shadowOf(a).getNextStartedActivity(); assertEquals(Intent.ACTION_DIAL, i.getAction()); assertEquals("tel", i.getData().getScheme());
    assertTrue(a.relatorio(), a.relatorio().contains("Falta a autorização para o telefone"));
    Shadows.shadowOf((android.app.Application) RuntimeEnvironment.getApplication()).grantPermissions("android.permission.CALL_PHONE", "android.permission.READ_PHONE_STATE");
    assertTrue(a.relatorio(), a.relatorio().contains("pelo iPhone: não"));
    android.telecom.TelecomManager t = (android.telecom.TelecomManager) a.getSystemService(Context.TELECOM_SERVICE);
    // o cartão do próprio rádio não serve: ligava com outro número
    android.telecom.PhoneAccountHandle sim = new android.telecom.PhoneAccountHandle(new ComponentName("com.android.phone", "x.Telephony"), "sim");
    t.registerPhoneAccount(android.telecom.PhoneAccount.builder(sim, "SIM").setCapabilities(android.telecom.PhoneAccount.CAPABILITY_CALL_PROVIDER).build()); Shadows.shadowOf(t).enablePhoneAccount(sim, true);
    assertTrue(a.relatorio(), a.relatorio().contains("pelo iPhone: não")); assertEquals(Intent.ACTION_DIAL, ligarAoPrimeiro(l).getAction());
    android.telecom.PhoneAccountHandle h = new android.telecom.PhoneAccountHandle(new ComponentName("com.android.bluetooth", "x.Hfp"), "iphone");
    t.registerPhoneAccount(android.telecom.PhoneAccount.builder(h, "iPhone").setCapabilities(android.telecom.PhoneAccount.CAPABILITY_CALL_PROVIDER).build());
    Shadows.shadowOf(t).enablePhoneAccount(h, true);
    assertTrue(a.relatorio(), a.relatorio().contains("pelo iPhone: sim"));
    Intent d = ligarAoPrimeiro(l); assertEquals(Intent.ACTION_CALL, d.getAction()); assertEquals(h, d.getParcelableExtra(android.telecom.TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE));
    // a app escolhida manda; uma que não aceita números só abre, com o número copiado
    instalar("com.radio.verde", "Telefone", Intent.ACTION_DIAL); instalar("com.radio.btphone", "Bluetooth", null);
    tocar("App que faz a chamada"); foto(ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView(), "escolher"); escolher("com.radio.verde");
    d = ligarAoPrimeiro(l); assertEquals("com.radio.verde", d.getPackage()); assertEquals(Intent.ACTION_DIAL, d.getAction()); assertEquals("tel", d.getData().getScheme());
    tocar("App que faz a chamada"); escolher("com.radio.btphone");
    d = ligarAoPrimeiro(l); assertEquals(Intent.ACTION_MAIN, d.getAction()); assertEquals("com.radio.btphone", d.getComponent().getPackageName());
    assertTrue(((android.content.ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE)).getPrimaryClip().getItemAt(0).getText().length() > 0);
    assertTrue(a.relatorio(), a.relatorio().contains("Telefone (com.radio.verde): aceita números")); assertTrue(a.relatorio(), a.relatorio().contains("(com.radio.btphone): só abre"));
    tocar("App que faz a chamada"); escolher("Automático"); assertEquals(Intent.ACTION_CALL, ligarAoPrimeiro(l).getAction());
    // sem o iPhone no Android, o automático abre o Bluetooth do fabricante em vez de ligar pelo cartão do rádio
    t.unregisterPhoneAccount(h); d = ligarAoPrimeiro(l); assertEquals(Intent.ACTION_MAIN, d.getAction()); assertEquals("com.radio.btphone", d.getComponent().getPackageName());
    g.apagarImportados(); assertEquals(1, Falsa.raw.size());
  }

  /** O serviço do fabricante, tal como o programa dele o faz: número em tel:, estado num aviso guardado. */
  private void estadoDoRadio(int e) throws Exception { a.sendStickyBroadcast(new Intent(ServicoDoRadio.ESTADO).putExtra("current_state", e)); esperar(); }
  private List<Intent> pedidos() { List<Intent> r = new ArrayList<>(); for (Intent i : Shadows.shadowOf((android.app.Application) RuntimeEnvironment.getApplication()).getBroadcastIntents()) if (ServicoDoRadio.LIGAR.equals(i.getAction())) r.add(i); return r; }
  private void passar(int s) throws Exception { Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(s)); esperar(); }

  @Test public void ligarPeloServicoDoRadio() throws Exception {
    Context x = RuntimeEnvironment.getApplication(); Leitura.notas(x).edit().putString("app_chamadas", "com.radio.verde").commit();
    Leitura.gravar(x, "BEGIN:VCARD\nFN:Ana\nTEL:+351 912-345 678\nEND:VCARD\nBEGIN:VCARD\nFN:Saldo\nTEL:*123#\nEND:VCARD\n".getBytes());
    abrir(); instalar("android.car.app.bt", "Bluetooth", null); instalar("com.radio.verde", "Telefone", Intent.ACTION_DIAL); instalar(ServicoDoRadio.PACOTE, "Serviço", null);
    ListView l = null; for (View v : vistas(a.getWindow().getDecorView())) if (v instanceof ListView) l = (ListView) v;
    // sem telemóvel ligado: avisa e não pede nada
    estadoDoRadio(1); assertNull(ligarAoPrimeiro(l)); assertTrue(janela(), janela().contains("Liga o iPhone")); assertEquals(0, pedidos().size()); foto(ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView(), "semiphone");
    // ligado: segue o número limpo, só para o serviço, e não abre app nenhuma
    estadoDoRadio(3); assertNull(ligarAoPrimeiro(l)); assertEquals(1, pedidos().size()); Intent p = pedidos().get(0);
    assertEquals("tel:%2B351912345678", p.getData().toString()); assertEquals("+351912345678", p.getData().getSchemeSpecificPart()); assertEquals(ServicoDoRadio.PACOTE, p.getPackage());
    AlertDialog antes = ShadowAlertDialog.getLatestAlertDialog(); estadoDoRadio(4); passar(15); assertSame("a chamada começou: sem avisos", antes, ShadowAlertDialog.getLatestAlertDialog());
    assertNull(ligarAoPrimeiro(l)); assertEquals("já em chamada", 1, pedidos().size());
    // o rádio não reage: oferece a app do fabricante
    estadoDoRadio(3); ligarAoPrimeiro(l); assertEquals(2, pedidos().size()); passar(15); assertTrue(janela(), janela().contains("Vê se o iPhone está a chamar"));
    ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick(); esperar(); assertEquals("android.car.app.bt", Shadows.shadowOf(a).getNextStartedActivity().getComponent().getPackageName());
    assertTrue(a.relatorio(), a.relatorio().contains("sim, pelo serviço do rádio (estado 3)"));
    // *123# chegaria lá como 123: vai pela app, com o número copiado
    while (Shadows.shadowOf(a).getNextStartedActivity() != null) { }
    for (int i = 0; i < l.getCount(); i++) if (l.getItemAtPosition(i) instanceof String[] && ((String[]) l.getItemAtPosition(i))[0].equals("Saldo")) { Shadows.shadowOf(l).performItemClick(i); break; }
    esperar(); ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick(); esperar();
    assertEquals(2, pedidos().size()); assertEquals("android.car.app.bt", Shadows.shadowOf(a).getNextStartedActivity().getComponent().getPackageName());
    assertNull(ServicoDoRadio.limpo("912,1")); assertNull(ServicoDoRadio.limpo("")); assertEquals("912345678", ServicoDoRadio.limpo("\u202a(912) 345.678\u202c"));
    // uma escolha feita agora continua a mandar
    tocar("App que faz a chamada"); escolher("com.radio.verde"); assertEquals("com.radio.verde", ligarAoPrimeiro(l).getPackage()); assertEquals(2, pedidos().size());
    Leitura.notas(x).edit().remove("app_que_liga").commit();
  }

  /** Central de imitação: guarda onde está o som e troca-o quando lhe pedem, como as duas setas. */
  static class Central extends android.os.Binder {
    int som = -1, trocas, largas; String numero = "", endereco = ""; boolean muda, surda; // muda: não diz onde está o som; surda: a primeira troca não pega
    Central() { attachInterface(null, "android.car.server.ICarService"); }
    @Override protected boolean onTransact(int c, android.os.Parcel p, android.os.Parcel q, int f) {
      p.enforceInterface("android.car.server.ICarService"); String o = p.readString(); assertEquals("00null", "" + p.readInt() + p.readInt() + p.readString());
      if (c == 6 && o.equals("request.bt.voice_to_phone")) { largas++; if (som >= 0) som = 1; return true; }
      if (c == 6) { assertEquals("request.bt.voice_switch 0 0 1 0", o + " " + p.readInt() + " " + p.readInt() + " " + f + " " + p.dataAvail()); trocas++; if (surda) surda = false; else if (som >= 0) som = 1 - som; return true; }
      assertEquals(5, c); assertEquals("request.dm.get_value", o); assertEquals(1, p.readInt()); android.os.Bundle b = android.os.Bundle.CREATOR.createFromParcel(p); assertEquals(0, p.readInt()); assertEquals(0, p.dataAvail());
      if (b.getString("key").equals("state.bt.remote_addr")) { assertEquals(6, b.getInt("type")); b.putString("value", endereco); }
      else if (!b.getString("key").equals("state.bt.voice_state") && !b.getString("key").equals("state.bt.call_number")) { }
      else if (b.getString("key").equals("state.bt.voice_state")) { assertEquals(2, b.getInt("type")); if (!muda && som >= 0) b.putInt("value", som); } else { assertEquals("state.bt.call_number", b.getString("key")); assertEquals(6, b.getInt("type")); b.putString("value", numero); }
      q.writeNoException(); q.writeInt(1); q.writeInt(1); b.writeToParcel(q, 1); return true;
    }
  }

  /** As recentes, como o rádio as guarda: sem hora, com o nome que ele tiver. */
  public static class Chamadas extends android.content.ContentProvider {
    @Override public boolean onCreate() { return true; }
    @Override public android.database.Cursor query(android.net.Uri u, String[] p, String s, String[] a, String o) {
      assertEquals("content://carbt/calllog/A1B2C3D4E5F6", u.toString()); android.database.MatrixCursor m = new android.database.MatrixCursor(p);
      Object[][] l = {{1, "", "+351912345678", 3}, {2, "", "912345678", 3}, {3, null, null, 3}, {4, "Oficina", "219000111", 3}, {5, "", "933000222", 3}, {6, "", "912345678", 1}};
      for (Object[] x : l) if (s == null || s.equals("_type=" + x[3])) { Object[] y = new Object[p.length]; for (int i = 0; i < p.length; i++) y[i] = p[i].equals("_id") ? x[0] : p[i].equals("_name") ? x[1] : p[i].equals("_phone") ? x[2] : p[i].equals("_type") ? x[3] : (Object) 0; m.addRow(y); }
      return m;
    }
    @Override public String getType(android.net.Uri u) { return null; }
    @Override public android.net.Uri insert(android.net.Uri u, android.content.ContentValues v) { throw new AssertionError(); }
    @Override public int delete(android.net.Uri u, String s, String[] a) { throw new AssertionError(); }
    @Override public int update(android.net.Uri u, android.content.ContentValues v, String s, String[] a) { throw new AssertionError(); }
  }

  @Test public void chamadasRecentes() throws Exception {
    Context x = RuntimeEnvironment.getApplication(); Leitura.gravar(x, "BEGIN:VCARD\nFN:Ana\nTEL:912345678\nEND:VCARD\n".getBytes());
    abrir(); instalar("android.car.app.bt", "Bluetooth", null); instalar(ServicoDoRadio.PACOTE, "Serviço", null); estadoDoRadio(3);
    tocar("Recentes"); esperar(); assertTrue(ecra(), ecra().contains("Liga o iPhone ao Bluetooth"));
    Central b = new Central(); b.endereco = "a1b2c3d4e5f6"; ServicoDoRadio.nosTestes = b; org.robolectric.shadows.ShadowContentResolver.registerProviderInternal("carbt", new Chamadas());
    try {
      List<String> v = new ArrayList<>(); for (String[] c : Recentes.ler(x, Recentes.PERDIDAS)) v.add(String.join("|", c));
      assertEquals("[Ana|+351912345678|2, Número privado||1, Oficina|219000111|1, 933 000 222|933000222|1]", v.toString()); assertTrue(Recentes.ler(x, Recentes.RECEBIDAS).isEmpty());
      tocar("Recentes"); esperar(); foto(a.getWindow().getDecorView(), "recentes"); assertTrue(ecra(), ecra().contains("Ana (2)"));
      tocar("Recebidas"); esperar(); assertTrue(ecra(), ecra().contains("Não há chamadas aqui"));
      tocar("Feitas"); esperar(); ListView l = null; for (View w : vistas(a.getWindow().getDecorView())) if (w instanceof ListView && w.isShown()) l = (ListView) w;
      assertEquals(1, l.getCount()); int antes = pedidos().size(); ligarAoPrimeiro(l); assertEquals(antes + 1, pedidos().size()); assertEquals("tel:912345678", pedidos().get(antes).getDataString());
    } finally { ServicoDoRadio.nosTestes = null; }
  }

  @Test public void aberturaComLogo() throws Exception {
    abrir(); assertEquals(R.style.Alo, a.getPackageManager().getActivityInfo(a.getComponentName(), 0).getThemeResource());
    android.content.res.TypedArray t = a.getTheme().obtainStyledAttributes(new int[] {android.R.attr.windowBackground}); assertEquals(R.drawable.abertura, t.getResourceId(0, 0));
    View v = new View(a); v.setBackground(a.getDrawable(R.drawable.abertura)); v.layout(0, 0, 1024, 600); foto(v, "abertura");
    assertEquals(0xff000000, ((android.graphics.drawable.ColorDrawable) a.getWindow().getDecorView().getBackground()).getColor());
  }

  @Test public void somPassaParaOCarro() throws Exception {
    Context x = RuntimeEnvironment.getApplication(); Leitura.gravar(x, "BEGIN:VCARD\nFN:Ana\nTEL:912345678\nEND:VCARD\n".getBytes());
    abrir(); instalar("android.car.app.bt", "Bluetooth", null); instalar(ServicoDoRadio.PACOTE, "Serviço", null); estadoDoRadio(3);
    ListView l = null; for (View v : vistas(a.getWindow().getDecorView())) if (v instanceof ListView) l = (ListView) v;
    org.robolectric.android.controller.ServiceController<Vigia> s = Robolectric.buildService(Vigia.class).create().startCommand(0, 1); esperar();
    try {
      assertNotNull(Shadows.shadowOf(s.get()).getLastForegroundNotification());
      // sem central: a chamada segue na mesma e avisa
      ligarAoPrimeiro(l); estadoDoRadio(4); passar(4); assertTrue(ShadowToast.getTextOfLatestToast().contains("duas setas")); assertTrue(a.relatorio(), a.relatorio().contains("o rádio não deixa (") && a.relatorio().contains("som agora -1") && a.relatorio().contains("A acompanhar: sim") && a.relatorio().contains("Lista das recentes: não encontrada"));
      assertTrue(Shadows.shadowOf((android.app.Application) x).getNextStartedService() != null); estadoDoRadio(3);
      Central b = new Central(); ServicoDoRadio.nosTestes = b;
      // feita no Alô: troca mal o som abre no rádio, uma vez, e não volta a mexer quando atendem nem se o puserem à mão no rádio
      b.som = 1; ligarAoPrimeiro(l); estadoDoRadio(4); passar(1); assertEquals(0, b.trocas); b.som = 0; passar(1); assertEquals(1, b.trocas); assertEquals(1, b.som); estadoDoRadio(6); passar(5); b.som = 0; passar(20); assertEquals(1, b.trocas); estadoDoRadio(3);
      assertTrue(a.relatorio(), a.relatorio().contains("feita no Alô, som 1; ") && a.relatorio().contains("troquei") && !a.relatorio().contains("912345678"));
      // ficou 0 da anterior: espera um pouco antes de trocar; e repete se não pegou
      b.trocas = 0; b.surda = true; ligarAoPrimeiro(l); estadoDoRadio(4); assertEquals(0, b.trocas); passar(1); esperar(); passar(1); assertEquals(1, b.trocas); assertEquals(0, b.som); passar(2); assertEquals(2, b.trocas); assertEquals(1, b.som); passar(20); assertEquals(2, b.trocas); estadoDoRadio(3);
      // o rádio não diz onde está o som: nas do Alô troca uma vez, nas recebidas não arrisca
      b.muda = true; b.trocas = 0; ligarAoPrimeiro(l); estadoDoRadio(4); passar(1); assertEquals(0, b.trocas); passar(3); estadoDoRadio(6); passar(20); assertEquals(1, b.trocas); estadoDoRadio(3);
      assertEquals("nas do Alô não se pede as duas coisas", 0, b.largas); estadoDoRadio(5); passar(5); assertEquals(0, b.largas); estadoDoRadio(6); passar(20); assertEquals(1, b.trocas); assertEquals(2, b.largas); estadoDoRadio(3); b.muda = false;
      // recebida: diz quem é, não mexe enquanto toca, e troca se atenderem no rádio
      b.trocas = 0; b.som = 1; b.numero = "+351912345678"; ShadowToast.reset(); estadoDoRadio(5); passar(1); esperar(); passar(1); assertEquals("📞 Ana", ShadowToast.getTextOfLatestToast()); b.som = 0; passar(3); assertEquals(0, b.trocas);
      estadoDoRadio(6); passar(1); assertEquals(1, b.trocas); assertEquals(1, b.som); passar(20); assertEquals(1, b.trocas); estadoDoRadio(3);
      // recebida e atendida no carro: o som nunca abre no rádio, fica quieto. Número desconhecido: não diz nada
      b.numero = "999"; ShadowToast.reset(); estadoDoRadio(5); passar(2); esperar(); passar(1); assertNull(ShadowToast.getTextOfLatestToast()); estadoDoRadio(6); passar(20); assertEquals(1, b.trocas); estadoDoRadio(3);
      // desligaram antes de o som abrir
      ligarAoPrimeiro(l); estadoDoRadio(4); estadoDoRadio(3); b.som = 0; passar(5); assertEquals(1, b.trocas);
      tocar("Som das chamadas"); foto(ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView(), "som"); Shadows.shadowOf(ShadowAlertDialog.getLatestAlertDialog()).clickOnItem(1); esperar();
      ligarAoPrimeiro(l); estadoDoRadio(4); passar(5); assertEquals("desligado", 1, b.trocas); estadoDoRadio(3);
      new AoArrancar().onReceive(x, new Intent(Intent.ACTION_BOOT_COMPLETED)); assertEquals(Vigia.class.getName(), Shadows.shadowOf((android.app.Application) x).getNextStartedService().getComponent().getClassName());
    } finally { s.destroy(); ServicoDoRadio.nosTestes = null; Leitura.notas(x).edit().remove("som_no_carro").commit(); }
  }

  private Intent ligarAoPrimeiro(ListView l) throws Exception {
    while (Shadows.shadowOf(a).getNextStartedActivity() != null) { }
    Shadows.shadowOf(l).performItemClick(0); esperar(); ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick(); esperar();
    return Shadows.shadowOf(a).getNextStartedActivity();
  }

  private void escolher(String parte) throws Exception {
    ListView v = ShadowAlertDialog.getLatestAlertDialog().getListView();
    for (int i = 0; i < v.getCount(); i++) if (v.getItemAtPosition(i).toString().contains(parte)) { Shadows.shadowOf(v).performItemClick(i); esperar(); return; }
    fail("não está na lista: " + parte);
  }

  private void instalar(String pacote, String nome, String acao) throws Exception {
    org.robolectric.shadows.ShadowPackageManager p = Shadows.shadowOf(a.getPackageManager());
    android.content.pm.PackageInfo i = new android.content.pm.PackageInfo(); i.packageName = pacote;
    i.applicationInfo = new android.content.pm.ApplicationInfo(); i.applicationInfo.packageName = pacote; i.applicationInfo.nonLocalizedLabel = nome; p.installPackage(i);
    ComponentName c = new ComponentName(pacote, pacote + ".Ecra"); android.content.pm.ActivityInfo e = p.addActivityIfNotPresent(c); e.exported = true; p.addOrUpdateActivity(e);
    android.content.IntentFilter f = new android.content.IntentFilter(acao == null ? Intent.ACTION_MAIN : acao); f.addCategory(Intent.CATEGORY_DEFAULT);
    if (acao == null) f.addCategory(Intent.CATEGORY_LAUNCHER); else f.addDataScheme("tel");
    p.addIntentFilterForActivity(c, f);
  }

  private void ate(java.util.concurrent.Callable<Boolean> f) throws Exception { for (int i = 0; i < 60 && !f.call(); i++) esperar(); assertTrue(ecra(), f.call()); }

  @Test public void estudarOBluetooth() throws Exception {
    abrir(); tocar("iPhone"); tocar("Estudar o Bluetooth do rádio"); ate(() -> { AlertDialog d = ShadowAlertDialog.getLatestAlertDialog(); return d != null && janela().contains("Não encontrei"); });
    File pasta = java.nio.file.Files.createTempDirectory("bt").toFile(), apk = new File(pasta, "bt.apk"), oat = new File(pasta, "oat/arm64"); assertTrue(oat.mkdirs());
    try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new FileOutputStream(apk))) {
      for (String[] x : new String[][] {{"AndroidManifest.xml", "manifesto"}, {"classes.dex", "\0\1android.car.bt.action.DIAL\0\1android.telephony.PhoneX\0\45com.fabricante.bt.PEDIDO_DE_CHAMADA_X\0\32Landroid/car/bt/IBtPhoneX;\0"}, {"res/logo.png", "grande"}}) { z.putNextEntry(new java.util.zip.ZipEntry(x[0])); z.write(x[1].getBytes()); z.closeEntry(); }
    }
    java.nio.file.Files.write(new File(oat, "bt.vdex").toPath(), "\0android.car.service.bt.IBtCall\0".getBytes());
    // tamanho de uma app a sério: 40 MB de código têm de se ler depressa
    byte[] grande = new byte[40000000]; new Random(1).nextBytes(grande); byte[] fim = "\0android.car.bt.NO_FIM_CALL\0".getBytes(); System.arraycopy(fim, 0, grande, grande.length - fim.length, fim.length);
    java.nio.file.Files.write(new File(oat, "outro.vdex").toPath(), grande);
    instalar("android.car.app.bt", "Bluetooth", null);
    Shadows.shadowOf(a.getPackageManager()).getInternalMutablePackageInfo("android.car.app.bt").applicationInfo.sourceDir = apk.getPath();
    tocar("Estudar o Bluetooth do rádio"); long t0 = System.currentTimeMillis(); ate(() -> janela().contains("android.car.bt.action.DIAL")); System.out.println("estudo de 40 MB: " + (System.currentTimeMillis() - t0) + " ms");
    String j = janela(); assertTrue(j, j.contains("ecrã: android.car.app.bt.Ecra") && j.contains("android.car.service.bt.IBtCall") && j.contains("NO_FIM_CALL") && j.contains("com.fabricante.bt.PEDIDO") && j.contains("android.car.bt.IBtPhoneX\n")); assertFalse(j, j.contains("telephony.PhoneX"));
    foto(ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView(), "estudo");
    while (Shadows.shadowOf(a).getNextStartedActivity() != null) { }
    ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEUTRAL).performClick(); esperar();
    Intent e = Shadows.shadowOf(a).getNextStartedActivity().getParcelableExtra(Intent.EXTRA_INTENT); assertEquals(Intent.ACTION_SEND, e.getAction());
    Estudo p = Robolectric.setupContentProvider(Estudo.class, "pt.contactos.carro.estudo"); Set<String> n = new TreeSet<>();
    try (java.util.zip.ZipInputStream z = new java.util.zip.ZipInputStream(new android.os.ParcelFileDescriptor.AutoCloseInputStream(p.openFile(e.getParcelableExtra(Intent.EXTRA_STREAM), "r")))) { for (java.util.zip.ZipEntry x; (x = z.getNextEntry()) != null; ) n.add(x.getName()); }
    assertEquals("[android.car.app.bt/AndroidManifest.xml, android.car.app.bt/arm64-bt.vdex, android.car.app.bt/arm64-outro.vdex, android.car.app.bt/classes.dex, resumo.txt]", n.toString());
    try { p.openFile(Uri.parse("content://pt.contactos.carro.estudo/outro"), "r"); fail(); } catch (FileNotFoundException certo) { }
  }

  @Test public void atualizarAApp() throws Exception {
    final byte[] apk = java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(System.getProperty("apk")));
    Context x = RuntimeEnvironment.getApplication(); final int real = Versao.minha(x).versionCode;
    final String[] json = {"{\"codigo\":" + real + ",\"nome\":\"9.9\"}"};
    com.sun.net.httpserver.HttpServer s = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
    s.createContext("/", q -> { byte[] r = q.getRequestURI().getPath().endsWith(".apk") ? apk : json[0].getBytes(StandardCharsets.UTF_8); q.sendResponseHeaders(200, r.length); q.getResponseBody().write(r); q.close(); });
    s.start(); Versao.endereco = "http://127.0.0.1:" + s.getAddress().getPort() + "/";
    try {
      abrir(); tocar("iPhone"); String igual = "Atualizar a app (" + Versao.minha(x).versionName + ")"; assertTrue(ecra(), ecra().contains(igual));
      // sem autorização, leva às definições
      Shadows.shadowOf(x.getPackageManager()).setCanRequestPackageInstalls(false); tocar(igual);
      assertEquals(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Shadows.shadowOf(a).getNextStartedActivity().getAction());
      Shadows.shadowOf(x.getPackageManager()).setCanRequestPackageInstalls(true); c.pause().resume(); ate(() -> "Já tens a versão mais recente.".equals(ShadowToast.getTextOfLatestToast())); ate(() -> ecra().contains(igual)); ShadowToast.reset();
      tocar(igual); ate(() -> ecra().contains(igual)); ate(() -> "Já tens a versão mais recente.".equals(ShadowToast.getTextOfLatestToast()));
      // anunciada uma versão, mas o ficheiro ainda é o antigo: não instala
      json[0] = "{\"codigo\":" + (real + 1) + ",\"nome\":\"9.9\"}";
      c.destroy(); abrir(); ate(() -> ecra().contains("Instalar a versão nova (9.9)")); assertTrue(janela(), janela().contains("Alô 9.9")); foto(ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView(), "balao"); ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick(); esperar(); assertEquals("ao abrir só avisa", 0, x.getPackageManager().getPackageInstaller().getMySessions().size());
      tocar("Instalar a versão nova (9.9)"); ate(() -> String.valueOf(ShadowToast.getTextOfLatestToast()).startsWith("Não deu para descarregar"));
      assertEquals(0, x.getPackageManager().getPackageInstaller().getMySessions().size());
      // o "Atualizar" do aviso faz o mesmo que o botão
      ShadowToast.reset(); c.destroy(); abrir(); ate(() -> ecra().contains("Instalar a versão nova (9.9)")); ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick(); ate(() -> String.valueOf(ShadowToast.getTextOfLatestToast()).startsWith("Não deu para descarregar"));
      // a app instalada é mais antiga do que a publicada: descarrega e entrega ao Android
      json[0] = "{\"codigo\":" + real + ",\"nome\":\"9.9\"}";
      Shadows.shadowOf(x.getPackageManager()).getInternalMutablePackageInfo(x.getPackageName()).setLongVersionCode(real - 1);
      assertEquals(real - 1, Versao.minha(x).versionCode); Versao v = Versao.nova(x); assertEquals(real, v.codigo);
      v.instalar(x); assertEquals(1, x.getPackageManager().getPackageInstaller().getMySessions().size()); assertFalse(new File(x.getCacheDir(), "alo.apk").exists());
      // o Android pede confirmação: a app abre esse pedido
      while (Shadows.shadowOf(a).getNextStartedActivity() != null) { }
      x.sendBroadcast(new Intent(Versao.RESULTADO).setPackage(x.getPackageName()).putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION).putExtra(Intent.EXTRA_INTENT, new Intent("confirmar"))); esperar();
      assertEquals("confirmar", Shadows.shadowOf(a).getNextStartedActivity().getAction());
      foto(a.getWindow().getDecorView(), "versao");
    } finally { s.stop(0); }
  }

  @Test public void wifiAteAAgenda() throws Exception {
    abrir(); tocar("Receber por Wi-Fi");
    String m = janela(); foto(ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView(), "wifi");
    if (m.contains("Liga primeiro")) { System.out.println("AVISO: sem rede local neste ambiente"); return; }
    java.util.regex.Matcher x = java.util.regex.Pattern.compile("http://[0-9.]+:(\\d+)[\\s\\S]*Código: (\\d{6})").matcher(m); assertTrue(m, x.find());
    String[] r = ProtocoloTeste.pedir(Integer.parseInt(x.group(1)), "POST", x.group(2), "BEGIN:VCARD\nFN:Ana\nTEL:912\nEND:VCARD\n".getBytes());
    assertEquals(r[1], "200", r[0]); esperar();
    assertTrue(ecra(), ecra().contains("1 número nos"));
    ShadowAlertDialog.getLatestAlertDialog().dismiss(); esperar();
    try { ProtocoloTeste.pedir(Integer.parseInt(x.group(1)), "GET", null, null); fail(); } catch (IOException e) { /* fechou */ }
  }

  @Test public void bluetoothFalhaComAjuda() throws Exception {
    BluetoothAdapter b = BluetoothAdapter.getDefaultAdapter(); Shadows.shadowOf(b).setEnabled(true);
    abrir(); tocar("Ler do iPhone por Bluetooth"); assertTrue(janela(), janela().contains("não conhece nenhum"));
    BluetoothDevice d = ShadowBluetoothDevice.newInstance("00:11:22:33:44:55"); Shadows.shadowOf(d).setName("iPhone de teste");
    Shadows.shadowOf(d).setUuids(new ParcelUuid[] {new ParcelUuid(Leitura.AGENDA_DO_TELEMOVEL)});
    Shadows.shadowOf(b).setBondedDevices(Collections.singleton(d));
    assertTrue(a.relatorio(), a.relatorio().contains("iPhone de teste: oferece a agenda"));
    // o socket simulado liga mas nunca responde; fecha-se ao sair e a app não pode rebentar
    tocar("Ler do iPhone por Bluetooth"); assertTrue(ecra(), ecra().contains("A ligar a iPhone de teste"));
  }

  @Test public void semAutorizacoes() throws Exception {
    Shadows.shadowOf((android.app.Application) RuntimeEnvironment.getApplication()).denyPermissions("android.permission.READ_CONTACTS");
    abrir(); assertTrue(ecra(), ecra().contains("Faltam autorizações")); tocar("Receber por Wi-Fi");
  }

  @Test public void atualizaSozinha() throws Exception {
    Context x = RuntimeEnvironment.getApplication();
    byte[] v = "BEGIN:VCARD\nFN:Ana\nTEL:912\nEND:VCARD\n".getBytes();
    assertEquals(1, Leitura.gravar(x, v)); long antes = Falsa.id;
    assertEquals(1, Leitura.gravar(x, v)); assertEquals("sem mudanças não regrava", antes, Falsa.id);
    assertEquals(0, Leitura.gravar(x, new byte[0])); assertEquals(1, Falsa.raw.size());
    new Agenda(x.getContentResolver()).apagarImportados(); Leitura.gravar(x, v); assertEquals("apagados voltam", 1, Falsa.raw.size());
    Leitura.gravar(x, "BEGIN:VCARD\nFN:Rui\nTEL:913\nEND:VCARD\n".getBytes());
    assertEquals("Rui", new Agenda(x.getContentResolver()).lista().get(0)[0]); assertEquals(1, Falsa.raw.size());

    // seguidas, no mesmo milésimo, nunca ficam misturadas
    for (int k = 0; k < 300; k++) { new Agenda(x.getContentResolver()).substituir(gente(1, "P" + k)); assertEquals(1, Falsa.raw.size()); }
    BluetoothAdapter b = BluetoothAdapter.getDefaultAdapter(); Shadows.shadowOf(b).setEnabled(true);
    String m = "00:11:22:33:44:55";
    android.app.job.JobScheduler js = (android.app.job.JobScheduler) x.getSystemService(Context.JOB_SCHEDULER_SERVICE);
    Intent i = new Intent(BluetoothDevice.ACTION_ACL_CONNECTED).putExtra(BluetoothDevice.EXTRA_DEVICE, b.getRemoteDevice(m));
    new AoLigar().onReceive(x, i); assertEquals("aparelho desconhecido", 0, js.getAllPendingJobs().size());
    Leitura.notas(x).edit().putString("aparelho", m).putLong("quando", System.currentTimeMillis()).commit();
    new AoLigar().onReceive(x, i); assertEquals("acabou de ler", 0, js.getAllPendingJobs().size());
    Leitura.notas(x).edit().putLong("quando", 0).commit();
    new AoLigar().onReceive(x, i); assertEquals(1, js.getAllPendingJobs().size());
    abrir(); assertTrue(ecra(), ecra().contains("A atualizar os contactos"));
  }

  @Test public void aspetoDosNumeros() throws Exception {
    org.json.JSONArray j = new org.json.JSONArray(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("testes/numeros.json")), StandardCharsets.UTF_8));
    for (int i = 0; i < j.length(); i++) assertEquals(j.getJSONArray(i).getString(1), Principal.mostrar(j.getJSONArray(i).getString(0)));
  }

  @Test public void nomesEstranhos() {
    assertEquals("AF", Principal.iniciais("Ana Ferreira")); assertEquals("M", Principal.iniciais("Mãe")); assertEquals("#", Principal.iniciais("+351 912")); assertEquals("#", Principal.iniciais(" ")); assertEquals("ÉS", Principal.iniciais("élio da  silva "));
  }

  @Test @Config(qualifiers = "w800dp-h480dp-land-mdpi") public void ecraPequeno() throws Exception { abrir(); tocar("Teclado"); foto(a.getWindow().getDecorView(), "pequeno"); }

  /** O ecrã do rádio do Mercedes: cerca de 900 x 330 dp. */
  @Test @Config(qualifiers = "w900dp-h330dp-land-mdpi") public void ecraLargoEBaixo() throws Exception {
    StringBuilder v = new StringBuilder(); for (String n : "Ana,Bruno,Carla,Duarte,Eva,Filipe".split(",")) v.append("BEGIN:VCARD\nFN:").append(n).append("\nTEL:91\nEND:VCARD\n");
    Leitura.gravar(RuntimeEnvironment.getApplication(), v.toString().getBytes());
    abrir(); foto(a.getWindow().getDecorView(), "l1");
    tocar("Teclado"); for (String t : "9 1 2 3 4 5 6 7 8".split(" ")) tocar(t); foto(a.getWindow().getDecorView(), "l2");
    for (View w : vistas(a.getWindow().getDecorView())) if (w instanceof Button && w.isShown()) { android.graphics.Rect r = new android.graphics.Rect(); assertTrue(w.getGlobalVisibleRect(r)); assertTrue(w.getContentDescription() + " " + r, r.height() >= 60 && r.height() == w.getHeight()); }
    tocar("iPhone"); foto(a.getWindow().getDecorView(), "l3");
    assertNotNull(procurarTexto(a.getWindow().getDecorView(), "Diagnóstico"));
  }

  /** Contra os emuladores do Firebase com as regras verdadeiras; a conta é criada e enchida pela página do iPhone (testes/pagina.js). */
  private static List<Contacto> deJson(org.json.JSONArray a) throws Exception {
    List<Contacto> l = new ArrayList<>();
    for (int i = 0; i < a.length(); i++) { Contacto c = new Contacto(); c.nome = a.getJSONArray(i).getString(0); org.json.JSONArray t = a.getJSONArray(i).getJSONArray(1); for (int k = 0; k < t.length(); k++) { c.numeros.add(t.getJSONArray(k).getString(0)); c.tipos.add(t.getJSONArray(k).getInt(1)); } l.add(c); }
    return l;
  }
  private static String mostrar(List<Contacto> l) { StringBuilder b = new StringBuilder(); for (Contacto c : l) b.append(c.nome).append(c.numeros).append(c.tipos).append('\n'); return b.toString(); }

  @Test public void juntarRecentes() throws Exception {
    org.json.JSONObject j = new org.json.JSONObject(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("testes/juntar.json")), StandardCharsets.UTF_8));
    List<Contacto> novos = deJson(j.getJSONArray("novos")), r = Juntar.juntar(deJson(j.getJSONArray("base")), novos, new ArrayList<>());
    assertEquals(mostrar(deJson(j.getJSONArray("certo"))), mostrar(r));
    org.json.JSONArray q = new org.json.JSONArray(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("testes/todos.json")), StandardCharsets.UTF_8));
    for (int i = 0; i < q.length(); i++) {
      j = q.getJSONObject(i); List<String> t = new ArrayList<>(); for (int k = 0; k < j.getJSONArray("todos").length(); k++) t.add(j.getJSONArray("todos").getString(k));
      assertEquals(j.getString("que"), mostrar(deJson(j.getJSONArray("certo"))), mostrar(Juntar.juntar(deJson(j.getJSONArray("base")), deJson(j.getJSONArray("novos")), t)));
    }
    assertEquals("[912, 213]", Conta.osTodos("912\r\nabc\n213\n@@Ana\n999").toString()); assertEquals("[]", Conta.osTodos("@@Ana\n999").toString());
  }

  private static List<String> nomes(Context x) { List<String> r = new ArrayList<>(); for (String[] c : new Agenda(x.getContentResolver()).lista()) if (!r.contains(c[0])) r.add(c[0]); return r; }

  @Test public void contaVerdadeira() throws Exception {
    if (System.getProperty("emulador") == null) return;
    Conta.auth = "http://127.0.0.1:9099/identitytoolkit.googleapis.com"; Conta.token = "http://127.0.0.1:9099/securetoken.googleapis.com"; Conta.dados = "http://127.0.0.1:8085";
    Context x = RuntimeEnvironment.getApplication(); Leitura.notas(x).edit().clear().commit();
    abrir(); tocar("Entrar na conta"); foto(ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView(), "entrar");
    ShadowAlertDialog.getLatestAlertDialog().dismiss();
    try { Conta.entrar(x, "Zé Teste", "errada1"); fail(); } catch (Conta.Erro e) { assertTrue(Conta.explicar(e), Conta.explicar(e).contains("não estão certos")); }
    assertNull(Conta.quem(x));
    // favoritos: na primeira vez juntam-se; depois vale a última mudança, venha do iPhone ou do rádio
    SharedPreferences fp = x.getSharedPreferences("favoritos", Context.MODE_PRIVATE); fp.edit().clear().commit(); new Favoritos(fp).trocar(new String[] {"Do rádio", "55"});
    Conta.entrar(x, " Zé Teste ", "segredo1"); assertEquals("ze.teste", Conta.quem(x));
    assertEquals(6, Conta.atualizar(x)); assertEquals("707", Conta.doTexto("@@Ana\r\n91 2\n\n213\n@@Vazio\n@@\n707").get(1).nome); assertEquals("[91 2, 213]", Conta.doTexto("@@Ana\r\n91 2\n\n213\n@@Vazio\n@@\n707").get(0).numeros.toString());
    assertEquals("[707, Dra. Ana Conceição, Novo Amigo, Oficina, Lda, Rui <b>, Zita \"Zi\" Lopes]", nomes(x).toString());
    String os2 = "Rui <b>\t96\nDo rádio\t55\n"; assertEquals(os2, fp.getString("favoritos", "")); assertFalse(fp.getBoolean("pendente", true));
    fp.edit().putString("favoritos", "").commit(); Conta.atualizar(x); assertEquals("gravados na conta", os2, fp.getString("favoritos", ""));
    new Favoritos(fp).trocar(new String[] {"Do rádio", "55"}); Conta.enviarFavoritos(x); assertFalse(fp.getBoolean("pendente", true));
    fp.edit().putString("favoritos", os2).commit(); Conta.atualizar(x); assertEquals("tirado também na conta", "Rui <b>\t96\n", fp.getString("favoritos", ""));
    long antes = Falsa.id; assertEquals(6, Conta.atualizar(x)); assertEquals("sem mudanças não regrava", antes, Falsa.id);
    // o estudo do Bluetooth: em pedaços, e o segundo envio, mais curto, não deixa restos
    File z = new File(x.getCacheDir(), "z.zip"); byte[] dz = new byte[2500]; new Random(7).nextBytes(dz); Conta.PEDACO = 1000; List<String> passos = new ArrayList<>();
    java.nio.file.Files.write(z.toPath(), new byte[5500]); Conta.enviarEstudo(x, z, passos::add); assertEquals("[0%, 18%, 36%, 54%, 72%, 90%]", passos.toString());
    java.nio.file.Files.write(z.toPath(), dz); Conta.enviarEstudo(x, z, passos::add); java.nio.file.Files.write(java.nio.file.Paths.get(System.getProperty("fotos"), "estudo.bin"), dz);
    Conta.enviarRelatorio(x, Relatorio.chamadas(x)); Conta.enviarRelatorio(x, Relatorio.chamadas(x)); assertNotNull("a sessão continua", Conta.quem(x));
    c.destroy(); abrir(); assertTrue(ecra(), ecra().contains("Atualizar agora (ze.teste)")); tocar("iPhone"); foto(a.getWindow().getDecorView(), "comconta");
    tocar("Terminar sessão"); assertNull(Conta.quem(x)); assertEquals("os contactos ficam", 6, Falsa.raw.size());
    try { Conta.atualizar(x); fail(); } catch (Conta.Erro e) { assertEquals("FORA", e.codigo); }
  }

  @Test public void favoritosETeclado() throws Exception {
    Shadows.shadowOf((android.app.Application) RuntimeEnvironment.getApplication()).grantPermissions("android.permission.CALL_PHONE", "android.permission.READ_PHONE_STATE");
    Context x = RuntimeEnvironment.getApplication();
    StringBuilder v = new StringBuilder(); String[] g = {"Ana Ferreira", "Carlos Mendes", "Casa", "Mãe", "Oficina", "Rui Almeida", "Sofia Martins com um nome mesmo muito comprido"};
    for (int i = 0; i < g.length; i++) v.append("BEGIN:VCARD\nFN:").append(g[i]).append("\nTEL:55501").append(10 + i).append("\nEND:VCARD\n");
    Leitura.gravar(x, v.toString().getBytes(StandardCharsets.UTF_8));
    abrir(); foto(a.getWindow().getDecorView(), "contactos");
    ListView l = null; GridView gr = null; for (View w : vistas(a.getWindow().getDecorView())) { if (w instanceof ListView) l = (ListView) w; if (w instanceof GridView) gr = (GridView) w; }
    for (int i : new int[] {3, 2, 6, 0}) { ((ViewGroup) ((ViewGroup) l.getAdapter().getView(i, null, l)).getChildAt(1)).getChildAt(3).performClick(); esperar(); }
    assertEquals(4, gr.getAdapter().getCount()); assertNull("a estrela não liga", Shadows.shadowOf(a).getNextStartedActivity());
    ((ViewGroup) ((ViewGroup) l.getChildAt(0)).getChildAt(1)).getChildAt(3).performClick(); assertEquals(3, gr.getAdapter().getCount());
    // a mãe mudou de número no iPhone; ao reabrir, o favorito acompanha e a app abre nos favoritos
    Leitura.gravar(x, v.toString().replace("5550113", "5550199").getBytes(StandardCharsets.UTF_8));
    c.destroy(); abrir();
    for (View w : vistas(a.getWindow().getDecorView())) if (w instanceof GridView) gr = (GridView) w;
    assertTrue(gr.isShown()); assertEquals("5550199", ((String[]) gr.getAdapter().getItem(0))[1]); foto(a.getWindow().getDecorView(), "favoritos");
    gr.performItemClick(gr.getChildAt(0), 0, 0); esperar(); foto(ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView(), "ligar");
    ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick(); esperar();
    assertEquals("5550199", Shadows.shadowOf(a).getNextStartedActivity().getData().getSchemeSpecificPart());

    tocar("Teclado"); tocar("Ligar"); assertNull("sem número não liga", Shadows.shadowOf(a).getNextStartedActivity());
    for (View w : vistas(a.getWindow().getDecorView())) if (w instanceof Button && "0".contentEquals(w.getContentDescription() == null ? "" : w.getContentDescription())) w.performLongClick();
    for (String t : "3 5 1 9 * 0 # 7".split(" ")) tocar(t);
    tocar("Apagar"); assertNotNull(ecra(), procurarTexto(a.getWindow().getDecorView(), "+3519*0#")); foto(a.getWindow().getDecorView(), "teclado");
    tocar("Ligar"); assertEquals("+3519*0#", Shadows.shadowOf(a).getNextStartedActivity().getData().getSchemeSpecificPart());
    tocar("iPhone"); foto(a.getWindow().getDecorView(), "iphone");
  }
}
