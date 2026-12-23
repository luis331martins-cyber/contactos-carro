package pt.contactos.carro;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelUuid;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@SuppressLint({"MissingPermission", "SetTextI18n"}) // as permissões são pedidas ao abrir e as falhas tratadas
public class Principal extends Activity {
  private static final int FUNDO = 0xff111418, CAIXA = 0xff232930, AZUL = 0xff1565c0, CLARO = 0xffc3cad2, VERDE = 0xff2e7d32, AMARELO = 0xffffc107;
  private static final int FAVORITOS = 0, CONTACTOS = 1, TECLADO = 2, IPHONE = 3;
  private final List<String[]> todos = new ArrayList<>(), visiveis = new ArrayList<>();
  private TextView estado;
  private EditText procura;
  private Button ler, receber;
  private BaseAdapter adaptador, adaptadorFavoritos;
  private Favoritos favoritos;
  private final View[] paginas = new View[4];
  private final Button[] separadores = new Button[4];
  private TextView marcado;
  private int pagina = -1;
  private Agenda agenda;
  private Recebedor recebedor;
  private boolean aLer;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    agenda = new Agenda(getContentResolver());
    favoritos = new Favoritos(getSharedPreferences("favoritos", MODE_PRIVATE));
    LinearLayout tudo = new LinearLayout(this);
    tudo.setOrientation(LinearLayout.VERTICAL);
    tudo.setBackgroundColor(FUNDO);
    tudo.setPadding(dp(20), dp(12), dp(20), 0);
    tudo.setFocusableInTouchMode(true); // para a pesquisa não abrir logo o teclado
    LinearLayout barra = new LinearLayout(this);
    String[] nomes = {"Favoritos", "Contactos", "Teclado", "iPhone"};
    for (int i = 0; i < 4; i++) { final int n = i; separadores[i] = botao(barra, nomes[i], CAIXA, v -> mostrar(n)); }
    tudo.addView(barra);
    estado = texto("", 18, CLARO);
    estado.setPadding(dp(4), dp(8), dp(4), dp(8));
    tudo.addView(estado);
    LinearLayout contactos = coluna();
    procura = new EditText(this);
    procura.setHint("Procurar");
    procura.setSingleLine(true);
    procura.setTextSize(20);
    procura.setTextColor(Color.WHITE);
    procura.setHintTextColor(CLARO);
    procura.setBackground(caixa(CAIXA));
    procura.setPadding(dp(16), dp(12), dp(16), dp(12));
    procura.addTextChangedListener(new TextWatcher() {
      @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
      @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
      @Override public void afterTextChanged(Editable e) { filtrar(); }
    });
    contactos.addView(procura);
    ListView lista = new ListView(this);
    adaptador = new BaseAdapter() {
      @Override public int getCount() { return visiveis.size(); }
      @Override public Object getItem(int i) { return visiveis.get(i); }
      @Override public long getItemId(int i) { return i; }
      @Override public View getView(int i, View v, ViewGroup g) {
        LinearLayout l = (LinearLayout) v;
        if (l == null) {
          l = new LinearLayout(Principal.this);
          l.setGravity(Gravity.CENTER_VERTICAL);
          l.setPadding(dp(8), 0, 0, 0);
          TextView nome = texto("", 22, Color.WHITE), num = texto("", 20, CLARO);
          nome.setSingleLine(true);
          nome.setEllipsize(TextUtils.TruncateAt.END);
          num.setPadding(dp(16), 0, 0, 0);
          l.addView(nome, new LinearLayout.LayoutParams(0, -2, 1));
          l.addView(num);
          TextView estrela = texto("", 32, CLARO);
          estrela.setGravity(Gravity.CENTER);
          l.addView(estrela, new LinearLayout.LayoutParams(dp(80), dp(68)));
        }
        final String[] c = visiveis.get(i);
        TextView estrela = (TextView) l.getChildAt(2);
        boolean f = favoritos.tem(c);
        estrela.setText(f ? "★" : "☆");
        estrela.setTextColor(f ? AMARELO : CLARO);
        estrela.setContentDescription((f ? "Tirar dos favoritos: " : "Pôr nos favoritos: ") + c[0]);
        estrela.setOnClickListener(x -> { favoritos.trocar(c); notifyDataSetChanged(); adaptadorFavoritos.notifyDataSetChanged(); });
        ((TextView) l.getChildAt(0)).setText(visiveis.get(i)[0]);
        ((TextView) l.getChildAt(1)).setText(visiveis.get(i)[1]);
        return l;
      }
    };
    lista.setAdapter(adaptador);
    lista.setOnItemClickListener((p, v, i, id) -> perguntar(visiveis.get(i)));
    contactos.addView(lista, new LinearLayout.LayoutParams(-1, 0, 1));
    paginas[FAVORITOS] = paginaFavoritos();
    paginas[CONTACTOS] = contactos;
    paginas[TECLADO] = paginaTeclado();
    paginas[IPHONE] = paginaIphone();
    for (View p : paginas) tudo.addView(p, new LinearLayout.LayoutParams(-1, 0, 1));
    setContentView(tudo);
    mostrar(favoritos.lista.isEmpty() ? CONTACTOS : FAVORITOS);
    pedirPermissoes();
    atualizar();
  }

  // ---- páginas ----
  private void mostrar(int n) {
    pagina = n;
    for (int i = 0; i < 4; i++) {
      paginas[i].setVisibility(i == n ? View.VISIBLE : View.GONE);
      separadores[i].setBackground(caixa(i == n ? AZUL : CAIXA));
      separadores[i].setSelected(i == n);
    }
    estado.setVisibility(n == CONTACTOS || n == IPHONE ? View.VISIBLE : View.GONE);
    ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(procura.getWindowToken(), 0);
  }

  private LinearLayout coluna() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }

  private View paginaFavoritos() {
    LinearLayout l = coluna();
    l.setPadding(0, dp(12), 0, 0);
    TextView vazio = texto("Ainda não tens favoritos. Em Contactos, toca na estrela ao lado de um nome.", 22, CLARO);
    vazio.setGravity(Gravity.CENTER);
    GridView g = new GridView(this);
    g.setNumColumns(GridView.AUTO_FIT);
    g.setColumnWidth(dp(260));
    g.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
    g.setHorizontalSpacing(dp(12));
    g.setVerticalSpacing(dp(12));
    adaptadorFavoritos = new BaseAdapter() {
      @Override public int getCount() { return favoritos.lista.size(); }
      @Override public Object getItem(int i) { return favoritos.lista.get(i); }
      @Override public long getItemId(int i) { return i; }
      @Override public View getView(int i, View v, ViewGroup p) {
        LinearLayout c = (LinearLayout) v;
        if (c == null) {
          c = coluna();
          c.setGravity(Gravity.CENTER);
          c.setBackground(caixa(CAIXA));
          c.setPadding(dp(12), 0, dp(12), 0);
          c.setLayoutParams(new GridView.LayoutParams(-1, dp(120)));
          TextView nome = texto("", 26, Color.WHITE), num = texto("", 18, CLARO);
          nome.setSingleLine(true);
          nome.setEllipsize(TextUtils.TruncateAt.END);
          c.addView(nome);
          c.addView(num);
        }
        ((TextView) c.getChildAt(0)).setText(favoritos.lista.get(i)[0]);
        ((TextView) c.getChildAt(1)).setText(favoritos.lista.get(i)[1]);
        return c;
      }
    };
    g.setAdapter(adaptadorFavoritos);
    g.setEmptyView(vazio);
    g.setOnItemClickListener((p, v, i, id) -> perguntar(favoritos.lista.get(i)));
    l.addView(g, new LinearLayout.LayoutParams(-1, 0, 1));
    l.addView(vazio, new LinearLayout.LayoutParams(-1, 0, 1));
    return l;
  }

  private View paginaTeclado() {
    LinearLayout l = coluna();
    l.setPadding(0, dp(8), 0, dp(12));
    LinearLayout cima = new LinearLayout(this);
    marcado = texto("", 34, Color.WHITE);
    marcado.setSingleLine(true);
    marcado.setEllipsize(TextUtils.TruncateAt.START);
    marcado.setGravity(Gravity.CENTER);
    cima.addView(marcado, new LinearLayout.LayoutParams(0, -1, 3));
    Button apagar = botao(cima, "Apagar", CAIXA, v -> { String s = marcado.getText().toString(); if (!s.isEmpty()) marcado.setText(s.substring(0, s.length() - 1)); });
    apagar.setOnLongClickListener(v -> { marcado.setText(""); return true; });
    l.addView(cima, new LinearLayout.LayoutParams(-1, dp(64)));
    for (String linha : new String[] {"123", "456", "789", "*0#"}) {
      LinearLayout f = new LinearLayout(this);
      for (final char t : linha.toCharArray()) {
        Button b = botao(f, t == '0' ? "0 +" : String.valueOf(t), CAIXA, v -> tecla(t));
        b.setTextSize(28);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(0, 0, 0, 0);
        if (t == '0') b.setOnLongClickListener(v -> { tecla('+'); return true; });
      }
      LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, 0, 1);
      p.topMargin = dp(8);
      l.addView(f, p);
    }
    LinearLayout baixo = new LinearLayout(this);
    botao(baixo, "Ligar", VERDE, v -> { if (marcado.length() > 0) ligar(marcado.getText().toString()); }).setTextSize(26);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(72));
    p.topMargin = dp(8);
    l.addView(baixo, p);
    return l;
  }

  private void tecla(char c) { if (marcado.length() < 40) marcado.append(String.valueOf(c)); }

  private View paginaIphone() {
    LinearLayout l = coluna();
    LinearLayout f = new LinearLayout(this);
    ler = botao(f, "Ler do iPhone", AZUL, v -> escolherTelemovel());
    receber = botao(f, "Receber por Wi-Fi", CAIXA, v -> abrirRecebedor());
    botao(f, "Diagnóstico", CAIXA, v -> diagnostico());
    l.addView(f, new LinearLayout.LayoutParams(-1, dp(88)));
    TextView t = texto("Toca em Ler do iPhone uma vez, com ele ligado ao rádio. Depois os contactos atualizam-se sozinhos.\n\nSe o Bluetooth não der, usa Receber por Wi-Fi.", 20, CLARO);
    t.setPadding(dp(4), dp(20), dp(4), 0);
    l.addView(t);
    return l;
  }

  // ---- permissões ----
  private String[] emFalta() {
    List<String> f = new ArrayList<>();
    if (Build.VERSION.SDK_INT >= 23) {
      String[] todas = {Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS, Manifest.permission.BLUETOOTH_CONNECT};
      for (String p : todas) if (!(p.equals(Manifest.permission.BLUETOOTH_CONNECT) && Build.VERSION.SDK_INT < 31) && checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) f.add(p);
    }
    return f.toArray(new String[0]);
  }

  private boolean pedirPermissoes() {
    String[] f = emFalta();
    if (f.length == 0) return true;
    // as chamadas vão no mesmo pedido, mas recusá-las não impede o resto
    String[] tudo = java.util.Arrays.copyOf(f, f.length + 2);
    tudo[f.length] = Manifest.permission.CALL_PHONE;
    tudo[f.length + 1] = Manifest.permission.READ_PHONE_STATE;
    requestPermissions(tudo, 1);
    return false;
  }

  @Override public void onRequestPermissionsResult(int n, String[] p, int[] r) { atualizar(); }

  // ---- lista ----
  private void atualizar() {
    if (emFalta().length > 0) { estado.setText("Faltam autorizações. Em iPhone, toca em Ler do iPhone e aceita; se não aparecer nada, dá-as nas definições do rádio, em Aplicações."); return; }
    new Thread(() -> {
      List<String[]> l;
      String erro = null;
      try { l = agenda.lista(); } catch (RuntimeException e) { l = new ArrayList<>(); erro = "Não consegui abrir os contactos do rádio (" + e.getClass().getSimpleName() + "). Vê o Diagnóstico."; }
      final List<String[]> novos = l;
      final String mensagem = erro;
      runOnUiThread(() -> {
        todos.clear();
        todos.addAll(novos);
        favoritos.acompanhar(novos);
        adaptadorFavoritos.notifyDataSetChanged();
        if (novos.isEmpty() && favoritos.lista.isEmpty() && pagina == CONTACTOS) mostrar(IPHONE);
        if (mensagem != null) estado.setText(mensagem);
        else if (!aLer) estado.setText(novos.isEmpty() ? "Os contactos do rádio estão vazios. É por isso que as outras apps não mostram nenhum." : novos.size() + (novos.size() == 1 ? " número" : " números") + " nos contactos do rádio");
        filtrar();
      });
    }).start();
  }

  private void filtrar() {
    String q = simples(procura.getText().toString().trim()), algarismos = q.matches(".*\\p{L}.*") ? "" : q.replaceAll("[^0-9]", "");
    visiveis.clear();
    for (String[] c : todos) if (q.isEmpty() || simples(c[0]).contains(q) || !algarismos.isEmpty() && c[1].replaceAll("[^0-9]", "").contains(algarismos)) visiveis.add(c);
    adaptador.notifyDataSetChanged();
  }

  private static String simples(String s) { return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT); }

  private void perguntar(final String[] c) {
    AlertDialog d = new AlertDialog.Builder(this).setTitle("Ligar a " + c[0] + "?").setMessage(c[1]).setNegativeButton("Cancelar", null)
        .setPositiveButton("Ligar", (x, i) -> ligar(c[1])).show();
    aumentar(d);
    // a conduzir, os botões normais das janelas são pequenos demais
    for (int q : new int[] {AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_POSITIVE}) {
      Button b = d.getButton(q);
      b.setTextSize(24);
      b.setAllCaps(false);
      b.setTextColor(Color.WHITE);
      b.setMinHeight(dp(80));
      b.setMinWidth(dp(180));
      b.setBackground(caixa(q == AlertDialog.BUTTON_POSITIVE ? VERDE : 0xff3a424b));
      ((ViewGroup.MarginLayoutParams) b.getLayoutParams()).setMarginStart(dp(12));
    }
  }

  private boolean podeLigar() {
    return Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        && checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
  }

  /** Telefones que o Android do rádio sabe usar; o iPhone ligado por Bluetooth aparece aqui nos rádios que o permitem. */
  private List<PhoneAccountHandle> telefones() {
    TelecomManager t = Build.VERSION.SDK_INT < 23 ? null : (TelecomManager) getSystemService(Context.TELECOM_SERVICE);
    List<PhoneAccountHandle> l = t == null || !podeLigar() ? null : t.getCallCapablePhoneAccounts();
    return l == null ? Collections.<PhoneAccountHandle>emptyList() : l;
  }

  /** Liga logo se o Android tiver por onde; senão abre o telefone do rádio com o número escrito. */
  private void ligar(String numero) {
    Uri tel = Uri.fromParts("tel", numero, null);
    try { if (!telefones().isEmpty()) { startActivity(new Intent(Intent.ACTION_CALL, tel)); return; } }
    catch (RuntimeException e) { /* tenta a outra maneira */ }
    try { startActivity(new Intent(Intent.ACTION_DIAL, tel)); }
    catch (RuntimeException e) { Toast.makeText(this, "O telefone deste rádio não aceita chamadas pedidas por outras apps.", Toast.LENGTH_LONG).show(); }
  }

  // ---- 1.ª via: Bluetooth ----
  private List<BluetoothDevice> telemoveis() {
    BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
    List<BluetoothDevice> l = new ArrayList<>();
    if (a == null || a.getBondedDevices() == null) return l;
    for (BluetoothDevice d : a.getBondedDevices()) {
      BluetoothClass c = d.getBluetoothClass();
      if (temAgenda(d) || c == null || c.getMajorDeviceClass() == BluetoothClass.Device.Major.PHONE || c.getMajorDeviceClass() == BluetoothClass.Device.Major.UNCATEGORIZED) l.add(d);
    }
    return l;
  }

  private static boolean temAgenda(BluetoothDevice d) {
    ParcelUuid[] u = d.getUuids();
    if (u != null) for (ParcelUuid x : u) if (Leitura.AGENDA_DO_TELEMOVEL.equals(x.getUuid())) return true;
    return false;
  }

  private static String nome(BluetoothDevice d) { return d.getName() == null ? "Aparelho sem nome" : d.getName(); }

  private void escolherTelemovel() {
    if (!pedirPermissoes()) return;
    BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
    if (a == null) { avisar("Bluetooth fechado às apps", "Este rádio não deixa as apps usar o Bluetooth, por isso não consigo ler o iPhone por aí. Usa Receber por Wi-Fi."); return; }
    if (!a.isEnabled()) { avisar("Bluetooth desligado", "O Android diz que o Bluetooth está desligado. Se o iPhone está ligado ao rádio neste momento, o rádio usa um Bluetooth próprio, fechado às apps: usa Receber por Wi-Fi."); return; }
    final List<BluetoothDevice> l = telemoveis();
    if (l.isEmpty()) { avisar("Nenhum telemóvel à vista", "O Android não conhece nenhum telemóvel emparelhado. Se o iPhone está ligado ao rádio neste momento, o rádio usa um Bluetooth próprio, fechado às apps: usa Receber por Wi-Fi."); return; }
    if (l.size() == 1) { lerDe(l.get(0), false); return; }
    String[] nomes = new String[l.size()];
    for (int i = 0; i < nomes.length; i++) nomes[i] = nome(l.get(i));
    new AlertDialog.Builder(this).setTitle("Qual é o iPhone?").setItems(nomes, (d, i) -> lerDe(l.get(i), false)).show();
  }

  /** Ao abrir a app, atualiza sozinha a partir do iPhone que já foi lido uma vez. */
  private void lerSozinha() {
    if (emFalta().length > 0 || Leitura.recente(this)) return;
    try { BluetoothDevice d = Leitura.conhecido(this); if (d != null) lerDe(d, true); }
    catch (RuntimeException e) { /* fica o botão */ }
  }

  private void lerDe(final BluetoothDevice d, final boolean sozinha) {
    if (aLer) return;
    ocupado(true);
    estado.setText(sozinha ? "A atualizar os contactos…" : "A ligar a " + nome(d) + "…");
    final Context c = getApplicationContext();
    new Thread(() -> {
      try {
        int n = Leitura.ler(c, d, total -> runOnUiThread(() -> estado.setText("A receber… " + total / 1024 + " KB")));
        fim("leu " + n + " contactos", n == 0 || sozinha ? null : n + " contactos gravados no rádio. A partir de agora atualizam-se sozinhos.", n == 0
            ? "O iPhone respondeu, mas não entregou contactos. " + AUTORIZAR : null, sozinha);
      } catch (Leitura.Falha e) {
        String ajuda = e.passo.equals("gravar no rádio") ? "Li os contactos, mas o rádio não os deixou gravar."
            : e.getCause() instanceof Pbap.Recusado ? "O iPhone recusou entregar os contactos. " + AUTORIZAR
            : "Não consegui ler os contactos por Bluetooth. Pode ser a autorização no iPhone, ou o próprio rádio já estar a usar essa ligação. " + AUTORIZAR;
        fim(e.getMessage(), null, ajuda + "\n\nSe voltar a falhar, usa Receber por Wi-Fi.\n\n(" + e.getMessage() + ")", sozinha);
      }
    }).start();
  }

  private static final String AUTORIZAR = "No iPhone, vai a Definições › Bluetooth, toca no (i) ao lado do rádio, liga Sincronizar contactos e tenta outra vez.";

  private void fim(final String resumo, final String bom, final String mau, final boolean sozinha) {
    Leitura.notas(getApplicationContext()).edit().putString("resumo", resumo + (sozinha ? " (sozinha)" : "")).apply();
    runOnUiThread(() -> {
      ocupado(false);
      if (bom != null) Toast.makeText(this, bom, Toast.LENGTH_LONG).show();
      if (mau != null && !sozinha) avisar("Não deu por Bluetooth", mau);
      atualizar();
    });
  }

  // ---- 2.ª via: ficheiro enviado do iPhone pela rede local ----
  private void abrirRecebedor() {
    if (!pedirPermissoes()) return;
    List<String> enderecos = enderecos();
    if (enderecos.isEmpty()) { avisar("Sem rede", "Liga primeiro o rádio ao Hotspot Pessoal do iPhone, ou ao mesmo Wi-Fi do iPhone."); return; }
    try {
      recebedor = new Recebedor(dados -> {
        int n = Leitura.gravar(getApplicationContext(), dados);
        runOnUiThread(this::atualizar);
        return n == 0 ? "Este ficheiro não tem contactos com número. Escolhe o que exportaste da app Contactos." : "Feito! " + n + " contactos gravados no rádio.";
      });
    } catch (IOException e) { avisar("Não consegui abrir a receção", String.valueOf(e.getMessage())); return; }
    recebedor.start();
    StringBuilder s = new StringBuilder("Com o rádio ligado ao Hotspot do iPhone, ou ambos no mesmo Wi-Fi, abre no Safari do iPhone:\n");
    for (String e : enderecos) s.append("\nhttp://").append(e).append(":").append(recebedor.porta);
    s.append("\n\nCódigo: ").append(recebedor.codigo).append("\n\nA página explica o resto. Deixa esta janela aberta até acabar.");
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    AlertDialog d = new AlertDialog.Builder(this).setTitle("Receber por Wi-Fi").setMessage(s).setPositiveButton("Fechar", null).setCancelable(false).create();
    d.setOnDismissListener(x -> fecharRecebedor());
    d.show();
    aumentar(d);
  }

  private void fecharRecebedor() {
    if (recebedor != null) recebedor.fechar();
    recebedor = null;
    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  }

  private static List<String> enderecos() {
    List<String> l = new ArrayList<>();
    try {
      for (NetworkInterface i : Collections.list(NetworkInterface.getNetworkInterfaces()))
        if (i.isUp() && !i.isLoopback()) for (InetAddress a : Collections.list(i.getInetAddresses())) if (a instanceof Inet4Address && a.isSiteLocalAddress()) l.add(a.getHostAddress());
    } catch (IOException | RuntimeException e) { /* sem rede */ }
    return l;
  }

  // ---- diagnóstico ----
  private void diagnostico() {
    new Thread(() -> {
      final String s = relatorio();
      runOnUiThread(() -> {
        if (isFinishing()) return;
        AlertDialog d = new AlertDialog.Builder(this).setTitle("Diagnóstico").setMessage(s).setPositiveButton("Fechar", null)
            .setNeutralButton("Apagar importados", (x, i) -> confirmarApagar()).show();
        aumentar(d);
      });
    }).start();
  }

  String relatorio() {
    StringBuilder s = new StringBuilder("RÁDIO\n" + Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + "\n\nCONTACTOS DO ANDROID\n");
    try {
      Map<String, Integer> m = agenda.porConta();
      if (m == null) s.append("Este rádio não tem agenda do Android: nenhuma app consegue lá ver contactos.\n");
      else if (m.isEmpty()) s.append("Vazios. O Bluetooth do rádio guarda os contactos só para si; é por isso que as outras apps não os veem.\n");
      else for (Map.Entry<String, Integer> e : m.entrySet()) s.append(e.getValue()).append(": ").append(e.getKey()).append("\n");
    } catch (SecurityException e) { s.append("Falta a autorização para os contactos.\n"); }
    catch (RuntimeException e) { s.append("Erro ao abrir: ").append(e.getClass().getSimpleName()).append("\n"); }
    s.append("\nBLUETOOTH\n");
    try {
      BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
      if (a == null) s.append("Fechado às apps.\n");
      else if (!a.isEnabled()) s.append("O Android diz que está desligado. Se o iPhone está ligado agora, o rádio usa um Bluetooth próprio.\n");
      else if (a.getBondedDevices() == null || a.getBondedDevices().isEmpty()) s.append("Ligado, mas sem aparelhos emparelhados. Se o iPhone está ligado agora, o rádio usa um Bluetooth próprio.\n");
      else for (BluetoothDevice d : a.getBondedDevices()) s.append(nome(d)).append(temAgenda(d) ? ": oferece a agenda" : ": não anuncia agenda").append("\n");
    } catch (SecurityException e) { s.append("Falta a autorização para o Bluetooth.\n"); }
    s.append("Última leitura: ").append(Leitura.notas(this).getString("resumo", "ainda não foi feita")).append("\n\nCHAMADAS\n");
    try {
      if (!podeLigar()) s.append("Falta a autorização para o telefone.\n");
      List<PhoneAccountHandle> t = telefones();
      s.append(t.isEmpty() ? "Ligação direta: não disponível\n" : "Ligação direta: sim\n");
      for (PhoneAccountHandle h : t) s.append("  por ").append(h.getComponentName().flattenToShortString()).append("\n");
      List<ResolveInfo> r = getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:")), 0);
      if (r.isEmpty()) s.append("Nenhuma app aceita marcar números.\n");
      for (ResolveInfo x : r) s.append("Aceita marcar: ").append(x.activityInfo.packageName).append("\n");
      for (PackageInfo p : getPackageManager().getInstalledPackages(0))
        if (p.packageName.matches("(?i).*(bluetooth|btphone|dialer|phone|telecom|[._]bt).*")) s.append("App: ").append(p.packageName).append("\n");
    } catch (RuntimeException e) { s.append("Erro ao ver as chamadas: ").append(e.getClass().getSimpleName()).append("\n"); }
    return s.append("\nREDE\n").append(enderecos().isEmpty() ? "Sem rede local" : TextUtils.join(", ", enderecos())).toString();
  }

  private void confirmarApagar() {
    new AlertDialog.Builder(this).setTitle("Apagar os contactos importados?").setMessage("Saem do rádio só os que esta app gravou. No iPhone não muda nada.")
        .setNegativeButton("Cancelar", null).setPositiveButton("Apagar", (d, i) -> new Thread(() -> {
          try { agenda.apagarImportados(); } catch (RuntimeException e) { runOnUiThread(() -> avisar("Não consegui apagar", String.valueOf(e.getMessage()))); }
          runOnUiThread(this::atualizar);
        }).start()).show();
  }

  // ---- ecrã ----
  private void avisar(String titulo, String m) { if (!isFinishing() && !isDestroyed()) aumentar(new AlertDialog.Builder(this).setTitle(titulo).setMessage(m).setPositiveButton("OK", null).show()); }
  private static void aumentar(AlertDialog d) { TextView t = d.findViewById(android.R.id.message); if (t != null) { t.setTextSize(20); t.setTextIsSelectable(true); } }
  private void ocupado(boolean o) { aLer = o; ler.setEnabled(!o); receber.setEnabled(!o); ler.setAlpha(o ? .5f : 1); receber.setAlpha(o ? .5f : 1); }
  private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
  private TextView texto(String s, int sp, int cor) { TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(cor); return t; }
  private GradientDrawable caixa(int cor) { GradientDrawable g = new GradientDrawable(); g.setColor(cor); g.setCornerRadius(dp(12)); return g; }

  private Button botao(LinearLayout onde, String s, int cor, View.OnClickListener f) {
    Button b = new Button(this);
    b.setText(s);
    b.setAllCaps(false);
    b.setTextSize(20);
    b.setTextColor(Color.WHITE);
    b.setBackground(caixa(cor));
    b.setMinHeight(dp(64));
    b.setOnClickListener(f);
    LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -1, 1);
    if (onde.getChildCount() > 0) l.setMarginStart(dp(12));
    onde.addView(b, l);
    return b;
  }

  @Override protected void onStart() { super.onStart(); lerSozinha(); }

  @Override protected void onDestroy() { fecharRecebedor(); if (aLer) Leitura.largar(); super.onDestroy(); }
}
