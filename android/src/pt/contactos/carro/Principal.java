package pt.contactos.carro;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.content.IntentFilter;
import android.content.BroadcastReceiver;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.net.Uri;
import android.provider.Settings;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelUuid;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@SuppressLint({"MissingPermission", "SetTextI18n"}) // as permissões são pedidas ao abrir e as falhas tratadas
public class Principal extends Activity {
  private static final int FUNDO = 0xff000000, CAIXA = 0xff1c1c1e, TECLA = 0xff333336, AZUL = 0xff0a84ff, CLARO = 0xffa1a1a8, VERDE = 0xff30d158, AMARELO = 0xffffd60a, LINHA = 0xff38383a;
  private static final int FAVORITOS = 0, RECENTES = 1, CONTACTOS = 2, TECLADO = 3, IPHONE = 4;
  private static final String[] NOMES = {"Favoritos", "Recentes", "Contactos", "Teclado", "iPhone"};
  private final List<String[]> todos = new ArrayList<>(), visiveis = new ArrayList<>();
  private LinearLayout cabeca;
  private TextView titulo, estado;
  private EditText procura;
  private Button ler, receber, entrar, sair;
  private BaseAdapter adaptador, adaptadorFavoritos;
  private Favoritos favoritos;
  private final View[] paginas = new View[5];
  private final Button[] separadores = new Button[5];
  private TextView marcado;
  private int pagina = -1;
  private boolean baixo; // ecrãs largos e baixos, como os dos Mercedes: separadores ao lado e teclado em duas partes
  private Agenda agenda;
  private Recebedor recebedor;
  private boolean aLer;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(FUNDO)); // o logo é só para a abertura
    agenda = new Agenda(getContentResolver());
    favoritos = new Favoritos(getSharedPreferences("favoritos", MODE_PRIVATE));
    final Context app = getApplicationContext();
    favoritos.aoMudar(() -> new Thread(() -> Conta.enviarFavoritos(app)).start());
    baixo = getResources().getConfiguration().screenHeightDp < 460;
    LinearLayout tudo = new LinearLayout(this);
    tudo.setOrientation(LinearLayout.VERTICAL);
    tudo.setBackgroundColor(FUNDO);
    tudo.setPadding(dp(20), dp(12), dp(20), 0);
    tudo.setFocusableInTouchMode(true); // para a pesquisa não abrir logo o teclado
    cabeca = new LinearLayout(this);
    cabeca.setGravity(Gravity.BOTTOM);
    titulo = texto("", 34, Color.WHITE);
    titulo.setTypeface(Typeface.DEFAULT_BOLD);
    cabeca.addView(titulo);
    estado = texto("", 17, CLARO);
    estado.setPadding(dp(16), 0, 0, dp(6));
    cabeca.addView(estado, new LinearLayout.LayoutParams(0, -2, 1));
    cabeca.setPadding(0, 0, 0, dp(8));
    tudo.addView(cabeca);
    LinearLayout contactos = coluna();
    procura = new EditText(this);
    procura.setHint("Procurar");
    procura.setSingleLine(true);
    procura.setTextSize(20);
    procura.setTextColor(Color.WHITE);
    procura.setHintTextColor(CLARO);
    procura.setBackground(caixa(CAIXA));
    procura.setPadding(dp(16), dp(10), dp(16), dp(10));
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
          l = coluna();
          TextView letra = texto("", 18, CLARO);
          letra.setTypeface(Typeface.DEFAULT_BOLD);
          letra.setPadding(0, dp(12), 0, dp(4));
          l.addView(letra);
          LinearLayout f = new LinearLayout(Principal.this);
          f.setGravity(Gravity.CENTER_VERTICAL);
          TextView nome = texto("", 22, Color.WHITE), num = texto("", 18, CLARO), estrela = texto("", 30, CLARO);
          nome.setSingleLine(true);
          nome.setEllipsize(TextUtils.TruncateAt.END);
          nome.setPadding(dp(14), 0, dp(14), 0);
          estrela.setGravity(Gravity.CENTER);
          f.addView(iniciais(18), new LinearLayout.LayoutParams(dp(46), dp(46)));
          f.addView(nome, new LinearLayout.LayoutParams(0, -2, 1));
          f.addView(num);
          f.addView(estrela, new LinearLayout.LayoutParams(dp(80), dp(68)));
          l.addView(f);
        }
        final String[] c = visiveis.get(i);
        String letra = letra(c[0]);
        l.getChildAt(0).setVisibility(i == 0 || !letra.equals(letra(visiveis.get(i - 1)[0])) ? View.VISIBLE : View.GONE);
        ((TextView) l.getChildAt(0)).setText(letra);
        LinearLayout fila = (LinearLayout) l.getChildAt(1);
        ((TextView) fila.getChildAt(0)).setText(iniciais(c[0]));
        ((TextView) fila.getChildAt(1)).setText(c[0]);
        ((TextView) fila.getChildAt(2)).setText(mostrar(c[1]));
        TextView estrela = (TextView) fila.getChildAt(3);
        boolean f = favoritos.tem(c);
        estrela.setText(f ? "★" : "☆");
        estrela.setTextColor(f ? AMARELO : CLARO);
        estrela.setContentDescription((f ? "Tirar dos favoritos: " : "Pôr nos favoritos: ") + c[0]);
        estrela.setOnClickListener(x -> { favoritos.trocar(c); notifyDataSetChanged(); adaptadorFavoritos.notifyDataSetChanged(); });
        return l;
      }
    };
    lista.setAdapter(adaptador);
    lista.setDivider(new ColorDrawable(LINHA));
    lista.setDividerHeight(1);
    lista.setOnItemClickListener((p, v, i, id) -> perguntar(visiveis.get(i)));
    contactos.addView(lista, new LinearLayout.LayoutParams(-1, 0, 1));
    paginas[FAVORITOS] = paginaFavoritos();
    paginas[RECENTES] = paginaRecentes();
    paginas[CONTACTOS] = contactos;
    paginas[TECLADO] = paginaTeclado();
    paginas[IPHONE] = paginaIphone();
    for (View p : paginas) tudo.addView(p, new LinearLayout.LayoutParams(-1, 0, 1));
    LinearLayout barra = baixo ? coluna() : new LinearLayout(this);
    int[] icones = {R.drawable.estrela, R.drawable.relogio, R.drawable.pessoa, R.drawable.teclas, R.drawable.telemovel};
    for (int i = 0; i < 5; i++) {
      final int n = i;
      Button x = separadores[i] = botao(barra, NOMES[i], FUNDO, v -> mostrar(n));
      x.setTextSize(14);
      x.setTypeface(Typeface.DEFAULT);
      x.setPadding(0, dp(9), 0, dp(6));
      x.setCompoundDrawablesWithIntrinsicBounds(null, getDrawable(icones[i]).mutate(), null, null);
      x.setCompoundDrawablePadding(dp(2));
      if (baixo) {
        x.setMinHeight(0);
        x.setMinimumHeight(0);
        x.setGravity(Gravity.CENTER);
        x.setPadding(0, dp(6), 0, dp(4));
        x.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1));
      }
    }
    View risco = new View(this);
    risco.setBackgroundColor(LINHA);
    if (baixo) {
      LinearLayout fora = new LinearLayout(this);
      fora.setBackgroundColor(FUNDO);
      fora.addView(barra, new LinearLayout.LayoutParams(dp(112), -1));
      fora.addView(risco, new LinearLayout.LayoutParams(1, -1));
      fora.addView(tudo, new LinearLayout.LayoutParams(0, -1, 1));
      setContentView(fora);
    } else {
      tudo.addView(risco, new LinearLayout.LayoutParams(-1, 1));
      tudo.addView(barra);
      setContentView(tudo);
    }
    mostrar(favoritos.lista.isEmpty() ? CONTACTOS : FAVORITOS);
    pedirPermissoes();
    atualizar();
    IntentFilter r = new IntentFilter(Versao.RESULTADO);
    if (Build.VERSION.SDK_INT >= 33) registerReceiver(instalador, r, Context.RECEIVER_NOT_EXPORTED); else registerReceiver(instalador, r);
  }

  // ---- páginas ----
  private void mostrar(int n) {
    pagina = n;
    for (int i = 0; i < 5; i++) {
      paginas[i].setVisibility(i == n ? View.VISIBLE : View.GONE);
      separadores[i].setTextColor(i == n ? AZUL : CLARO);
      separadores[i].getCompoundDrawables()[1].setTint(i == n ? AZUL : CLARO);
      separadores[i].setSelected(i == n);
    }
    titulo.setText(NOMES[n]);
    if (n == RECENTES) lerRecentes(tipoRecente);
    cabeca.setVisibility(n == TECLADO || baixo && n != IPHONE ? View.GONE : View.VISIBLE); // no teclado o espaço é para as teclas
    estado.setVisibility(n == CONTACTOS || n == IPHONE ? View.VISIBLE : View.GONE);
    ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(procura.getWindowToken(), 0);
  }

  private LinearLayout coluna() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }

  private View paginaFavoritos() {
    LinearLayout l = coluna();
    TextView vazio = texto("Ainda não tens favoritos. Em Contactos, toca na estrela ao lado de um nome.", 22, CLARO);
    vazio.setGravity(Gravity.CENTER);
    GridView g = new GridView(this);
    g.setNumColumns(GridView.AUTO_FIT);
    g.setColumnWidth(dp(210));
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
          c.setLayoutParams(new GridView.LayoutParams(-1, dp(176)));
          c.addView(iniciais(30), new LinearLayout.LayoutParams(dp(76), dp(76)));
          TextView nome = texto("", 24, Color.WHITE), num = texto("", 16, CLARO);
          nome.setPadding(0, dp(8), 0, 0);
          nome.setSingleLine(true);
          nome.setEllipsize(TextUtils.TruncateAt.END);
          c.addView(nome, new LinearLayout.LayoutParams(-2, -2));
          c.addView(num, new LinearLayout.LayoutParams(-2, -2));
        }
        ((TextView) c.getChildAt(0)).setText(iniciais(favoritos.lista.get(i)[0]));
        ((TextView) c.getChildAt(1)).setText(favoritos.lista.get(i)[0]);
        ((TextView) c.getChildAt(2)).setText(mostrar(favoritos.lista.get(i)[1]));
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

  // ---- recentes ----
  private static final int VERMELHO = 0xffff453a;
  private final List<String[]> recentes = new ArrayList<>();
  private final Button[] tipos = new Button[3];
  private BaseAdapter adaptadorRecentes;
  private TextView semRecentes;
  private int tipoRecente = Recentes.PERDIDAS;

  private View paginaRecentes() {
    LinearLayout l = coluna(), escolha = new LinearLayout(this);
    String[] n = {"Perdidas", "Recebidas", "Feitas"};
    for (int i = 0; i < 3; i++) {
      final int tipo = Recentes.PERDIDAS - i;
      tipos[i] = botao(escolha, n[i], CAIXA, v -> lerRecentes(tipo));
      LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(60), 1);
      if (i > 0) p.setMarginStart(dp(10));
      tipos[i].setLayoutParams(p);
    }
    l.addView(escolha);
    ListView lista = new ListView(this);
    adaptadorRecentes = new BaseAdapter() {
      @Override public int getCount() { return recentes.size(); }
      @Override public Object getItem(int i) { return recentes.get(i); }
      @Override public long getItemId(int i) { return i; }
      @Override public View getView(int i, View v, ViewGroup g) {
        LinearLayout f = (LinearLayout) v;
        if (f == null) {
          f = new LinearLayout(Principal.this);
          f.setGravity(Gravity.CENTER_VERTICAL);
          f.setMinimumHeight(dp(72));
          TextView nome = texto("", 22, Color.WHITE), num = texto("", 18, CLARO);
          nome.setSingleLine(true);
          nome.setEllipsize(TextUtils.TruncateAt.END);
          nome.setPadding(dp(14), 0, dp(14), 0);
          num.setPadding(0, 0, dp(14), 0);
          f.addView(iniciais(18), new LinearLayout.LayoutParams(dp(46), dp(46)));
          f.addView(nome, new LinearLayout.LayoutParams(0, -2, 1));
          f.addView(num);
        }
        String[] c = recentes.get(i);
        String numero = mostrar(c[1]);
        ((TextView) f.getChildAt(0)).setText(iniciais(c[0]));
        ((TextView) f.getChildAt(1)).setText(c[2].equals("1") ? c[0] : c[0] + " (" + c[2] + ")");
        ((TextView) f.getChildAt(1)).setTextColor(tipoRecente == Recentes.PERDIDAS ? VERMELHO : Color.WHITE);
        ((TextView) f.getChildAt(2)).setText(numero.equals(c[0]) ? "" : numero);
        return f;
      }
    };
    lista.setAdapter(adaptadorRecentes);
    lista.setDivider(new ColorDrawable(LINHA));
    lista.setDividerHeight(1);
    lista.setOnItemClickListener((p, v, i, id) -> { if (!recentes.get(i)[1].isEmpty()) perguntar(recentes.get(i)); });
    semRecentes = texto("", 22, CLARO);
    semRecentes.setGravity(Gravity.CENTER);
    lista.setEmptyView(semRecentes);
    l.addView(lista, new LinearLayout.LayoutParams(-1, 0, 1));
    l.addView(semRecentes, new LinearLayout.LayoutParams(-1, 0, 1));
    return l;
  }

  private void lerRecentes(final int tipo) {
    if (tipo != tipoRecente) { recentes.clear(); adaptadorRecentes.notifyDataSetChanged(); }
    tipoRecente = tipo;
    for (int i = 0; i < 3; i++) { boolean este = tipo == Recentes.PERDIDAS - i; tipos[i].setBackground(caixa(este ? AZUL : CAIXA)); tipos[i].setSelected(este); }
    semRecentes.setText("A ler as chamadas…");
    new Thread(() -> {
      final List<String[]> l = Recentes.ler(this, tipo);
      runOnUiThread(() -> {
        if (isFinishing() || tipo != tipoRecente) return;
        recentes.clear();
        if (l != null) recentes.addAll(l);
        semRecentes.setText(l == null ? "Liga o iPhone ao Bluetooth do rádio para veres aqui as chamadas recentes." : "Não há chamadas aqui.");
        adaptadorRecentes.notifyDataSetChanged();
      });
    }).start();
  }

  private View paginaTeclado() {
    LinearLayout l = coluna(), lado = coluna();
    l.setGravity(Gravity.CENTER_HORIZONTAL);
    l.setPadding(0, 0, 0, dp(8));
    marcado = texto("", 36, Color.WHITE);
    marcado.setSingleLine(true);
    marcado.setEllipsize(TextUtils.TruncateAt.START);
    marcado.setGravity(Gravity.CENTER);
    (baixo ? lado : l).addView(marcado, baixo ? new LinearLayout.LayoutParams(-1, 0, 1) : new LinearLayout.LayoutParams(-1, dp(56)));
    String[] letras = {"", "", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ"};
    for (String linha : new String[] {"123", "456", "789", "*0#"}) {
      LinearLayout f = filaDeTeclas(l);
      for (final char t : linha.toCharArray()) {
        String s = t == '0' ? "+" : t >= '1' && t <= '9' ? letras[t - '0'] : null;
        SpannableString x = new SpannableString(s == null ? String.valueOf(t) : t + "\n" + s);
        if (s != null && !s.isEmpty()) x.setSpan(new RelativeSizeSpan(.36f), 2, x.length(), 0);
        Button b = redondo(f, x, TECLA, v -> tecla(t));
        b.setTextSize(31);
        b.setContentDescription(String.valueOf(t));
        if (t == '0') b.setOnLongClickListener(v -> { tecla('+'); return true; });
      }
    }
    LinearLayout f = filaDeTeclas(baixo ? lado : l);
    f.addView(new View(this), new LinearLayout.LayoutParams(0, -1, 1));
    icone(redondo(f, "", VERDE, v -> { if (marcado.length() > 0) ligar(marcado.getText().toString()); }), R.drawable.telefone, "Ligar");
    Button apagar = redondo(f, "", FUNDO, v -> { String s = marcado.getText().toString(); if (!s.isEmpty()) marcado.setText(s.substring(0, s.length() - 1)); });
    apagar.setOnLongClickListener(v -> { marcado.setText(""); return true; });
    icone(apagar, R.drawable.apagar, "Apagar");
    if (!baixo) return l;
    lado.setGravity(Gravity.CENTER_HORIZONTAL);
    lado.setPadding(0, 0, 0, dp(8));
    LinearLayout dois = new LinearLayout(this);
    dois.addView(l, new LinearLayout.LayoutParams(dp(360), -1));
    dois.addView(lado, new LinearLayout.LayoutParams(0, -1, 1));
    return dois;
  }

  private LinearLayout filaDeTeclas(LinearLayout l) {
    LinearLayout f = new LinearLayout(this);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(360), 0, 1);
    p.topMargin = dp(baixo ? 4 : 8);
    l.addView(f, p);
    return f;
  }

  /** Tecla redonda que se ajusta à altura do ecrã; toda a célula à volta também conta como toque. */
  private Button redondo(LinearLayout f, CharSequence s, int cor, View.OnClickListener o) {
    Button b = botao(f, "", cor, o);
    b.setText(s);
    b.setTypeface(Typeface.DEFAULT);
    b.setMinHeight(0);
    b.setMinimumHeight(0);
    b.setPadding(0, 0, 0, 0);
    b.setIncludeFontPadding(false);
    b.setLineSpacing(0, .85f);
    b.setBackground(new Circulo(cor));
    ((LinearLayout.LayoutParams) b.getLayoutParams()).setMarginStart(0);
    return b;
  }

  private void icone(Button b, int qual, String nome) {
    b.setContentDescription(nome);
    ((Circulo) b.getBackground()).icone = getDrawable(qual);
  }

  /** Círculo ao centro, com o maior diâmetro que couber. */
  static final class Circulo extends Drawable {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int cor;
    private Drawable icone;
    Circulo(int cor) { this.cor = cor; }
    @Override public void draw(Canvas c) {
      Rect r = getBounds();
      boolean premido = false;
      for (int e : getState()) premido |= e == android.R.attr.state_pressed;
      p.setColor(premido ? 0xff6b6b70 : cor);
      c.drawCircle(r.exactCenterX(), r.exactCenterY(), Math.min(r.width(), r.height()) / 2f, p);
      if (icone == null) return;
      int m = Math.round(Math.min(r.width(), r.height()) * .22f);
      icone.setBounds(r.centerX() - m, r.centerY() - m, r.centerX() + m, r.centerY() + m);
      icone.draw(c);
    }
    @Override public boolean isStateful() { return true; }
    @Override protected boolean onStateChange(int[] s) { invalidateSelf(); return true; }
    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
  }

  // ---- iniciais ----
  private TextView iniciais(int sp) {
    TextView t = texto("", sp, Color.WHITE);
    t.setTypeface(Typeface.DEFAULT_BOLD);
    t.setGravity(Gravity.CENTER);
    GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0xff9a9ca8, 0xff6b6d78});
    g.setShape(GradientDrawable.OVAL);
    t.setBackground(g);
    return t;
  }

  static String iniciais(String nome) {
    StringBuilder s = new StringBuilder();
    String[] p = nome.trim().split("\\s+");
    for (int i : p.length > 1 ? new int[] {0, p.length - 1} : new int[] {0}) if (!p[i].isEmpty() && Character.isLetter(p[i].codePointAt(0))) s.appendCodePoint(Character.toUpperCase(p[i].codePointAt(0)));
    return s.length() == 0 ? "#" : s.toString();
  }

  private static String letra(String nome) {
    String s = simples(nome.trim());
    return s.isEmpty() || !Character.isLetter(s.charAt(0)) ? "#" : s.substring(0, 1).toUpperCase(Locale.ROOT);
  }

  private void tecla(char c) { if (marcado.length() < 40) marcado.append(String.valueOf(c)); }

  private View paginaIphone() {
    LinearLayout l = coluna();
    LinearLayout f = grupo(l);
    entrar = linha(f, "", v -> { if (Conta.quem(this) == null) pedirConta(); else pelaConta(false); });
    sair = linha(f, "Terminar sessão", v -> terminar());
    sair.setTextColor(0xffff453a);
    LinearLayout g = grupo(l);
    versao = linha(g, "Atualizar a app (" + Versao.minha(this).versionName + ")", v -> atualizarApp());
    linha(g, "App que faz a chamada", v -> escolherAppDeChamadas());
    linha(g, "Som das chamadas", v -> escolherSom());
    linha(g, "Estudar o Bluetooth do rádio", v -> estudar());
    linha(g, "Diagnóstico", v -> diagnostico());
    receber = linha(g, "Receber por Wi-Fi", v -> abrirRecebedor());
    ler = linha(g, "Ler do iPhone por Bluetooth", v -> escolherTelemovel());
    TextView t = texto("Entra com a conta do Norteo que usaste no iPhone. Depois os contactos atualizam-se sozinhos, sempre que o rádio tiver internet.", 18, CLARO);
    mostrarSessao();
    t.setPadding(dp(4), dp(20), dp(4), 0);
    l.addView(t);
    ScrollView r = new ScrollView(this);
    r.addView(l);
    return r;
  }

  private LinearLayout grupo(LinearLayout l) {
    LinearLayout f = coluna();
    f.setBackground(caixa(CAIXA));
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    if (l.getChildCount() > 0) p.topMargin = dp(16);
    l.addView(f, p);
    return f;
  }

  // ---- conta ----
  private void mostrarSessao() {
    String q = Conta.quem(this);
    entrar.setText(q == null ? "Entrar na conta" : "Atualizar agora (" + q + ")");
    sair.setEnabled(q != null);
    sair.setAlpha(q == null ? .4f : 1);
  }

  private void pedirConta() {
    if (!pedirPermissoes()) return;
    LinearLayout l = coluna();
    l.setPadding(dp(24), dp(8), dp(24), 0);
    final EditText nome = new EditText(this), senha = new EditText(this);
    nome.setHint("Nome ou e-mail");
    nome.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
    nome.setImeOptions(EditorInfo.IME_ACTION_NEXT);
    senha.setHint("Palavra-passe");
    senha.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    senha.setImeOptions(EditorInfo.IME_ACTION_DONE);
    for (EditText e : new EditText[] {nome, senha}) { e.setTextSize(20); e.setTextColor(Color.WHITE); e.setHintTextColor(CLARO); l.addView(e); }
    AlertDialog d = new AlertDialog.Builder(this).setTitle("Conta do Norteo").setView(l).setNegativeButton("Cancelar", null).setPositiveButton("Entrar", (x, i) -> {
      if (nome.length() == 0 || senha.length() == 0) { avisar("Falta escrever", "Escreve o nome ou e-mail e a palavra-passe."); return; }
      ocupado(true);
      estado.setText("A entrar…");
      final Context c = getApplicationContext();
      new Thread(() -> {
        String erro = null;
        try { Conta.entrar(c, nome.getText().toString(), senha.getText().toString()); PelaConta.marcar(c); }
        catch (Conta.Erro e) { erro = Conta.explicar(e); }
        final String mau = erro;
        runOnUiThread(() -> { ocupado(false); mostrarSessao(); if (mau == null) pelaConta(false); else { avisar("Não entrou", mau); atualizar(); } });
      }).start();
    }).show();
    aumentar(d);
  }

  private void pelaConta(final boolean sozinha) {
    if (aLer || !sozinha && !pedirPermissoes()) return;
    ocupado(true);
    estado.setText("A atualizar os contactos…");
    final Context c = getApplicationContext();
    new Thread(() -> {
      String erro = null, resumo;
      try {
        int n = Conta.atualizar(c);
        resumo = "conta: " + n + " contactos";
        if (n < 0) erro = "A conta ainda não tem contactos. Envia-os primeiro no iPhone.";
      } catch (Conta.Erro e) { erro = Conta.explicar(e); resumo = "conta: " + e.codigo; }
      Leitura.notas(c).edit().putString("resumo", resumo + (sozinha ? " (sozinha)" : "")).apply();
      final String mau = erro;
      runOnUiThread(() -> { ocupado(false); if (mau != null && !sozinha) avisar("Contactos por atualizar", mau); atualizar(); });
    }).start();
  }

  private void terminar() {
    PelaConta.desmarcar(this);
    Conta.sair(this);
    mostrarSessao();
    Toast.makeText(this, "Sessão terminada. Os contactos continuam no rádio.", Toast.LENGTH_LONG).show();
  }

  private Button linha(LinearLayout onde, String s, View.OnClickListener o) {
    if (onde.getChildCount() > 0) {
      View r = new View(this);
      r.setBackgroundColor(LINHA);
      LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, 1);
      p.setMarginStart(dp(20));
      onde.addView(r, p);
    }
    Button b = botao(onde, s, CAIXA, o);
    b.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(72)));
    b.setTypeface(Typeface.DEFAULT);
    b.setTextColor(AZUL);
    b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
    b.setPadding(dp(20), 0, dp(20), 0);
    return b;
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
    if (emFalta().length > 0) { estado.setText("Faltam autorizações. Em iPhone, toca em Entrar na conta e aceita; se não aparecer nada, dá-as nas definições do rádio, em Aplicações."); return; }
    new Thread(() -> {
      List<String[]> l;
      String erro = null;
      try { l = agenda.lista(); } catch (RuntimeException e) { l = new ArrayList<>(); erro = "Não consegui abrir os contactos do rádio (" + e.getClass().getSimpleName() + "). Vê o Diagnóstico."; }
      final List<String[]> novos = l;
      final String mensagem = erro;
      runOnUiThread(() -> {
        todos.clear();
        todos.addAll(novos);
        favoritos.ler();
        favoritos.acompanhar(novos);
        adaptadorFavoritos.notifyDataSetChanged();
        if (novos.isEmpty() && favoritos.lista.isEmpty() && pagina == CONTACTOS) mostrar(IPHONE);
        if (mensagem != null) estado.setText(mensagem);
        else if (!aLer) estado.setText(novos.isEmpty() ? "Os contactos do rádio estão vazios. É por isso que as outras apps não mostram nenhum." : novos.size() + (novos.size() == 1 ? " número" : " números") + " nos contactos do rádio");
        filtrar();
      });
    }).start();
  }

  /** Os números portugueses todos de 3 em 3 e sem o +351; os outros ficam como vieram. Igual a mostrarNumero em docs/app/app.js. */
  static String mostrar(String numero) {
    String n = ServicoDoRadio.limpo(numero);
    if (n == null || !n.matches("((\\+|00)351)?[2-9][0-9]{8}")) return numero;
    String d = n.substring(n.length() - 9);
    return d.substring(0, 3) + " " + d.substring(3, 6) + " " + d.substring(6);
  }

  private void filtrar() {
    String q = simples(procura.getText().toString().trim()), algarismos = q.matches(".*\\p{L}.*") ? "" : q.replaceAll("[^0-9]", "");
    visiveis.clear();
    for (String[] c : todos) if (q.isEmpty() || simples(c[0]).contains(q) || !algarismos.isEmpty() && c[1].replaceAll("[^0-9]", "").contains(algarismos)) visiveis.add(c);
    adaptador.notifyDataSetChanged();
  }

  private static String simples(String s) { return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT); }

  private void perguntar(final String[] c) {
    AlertDialog d = new AlertDialog.Builder(this).setTitle("Ligar a " + c[0] + "?").setMessage(mostrar(c[1])).setNegativeButton("Cancelar", null)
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
      b.setTypeface(Typeface.DEFAULT_BOLD);
      b.setBackground(caixa(q == AlertDialog.BUTTON_POSITIVE ? VERDE : 0xff48484a));
      ((ViewGroup.MarginLayoutParams) b.getLayoutParams()).setMarginStart(dp(12));
    }
  }

  private boolean podeLigar() {
    return Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        && checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
  }

  private List<PhoneAccountHandle> telefones() {
    TelecomManager t = Build.VERSION.SDK_INT < 23 ? null : (TelecomManager) getSystemService(Context.TELECOM_SERVICE);
    List<PhoneAccountHandle> l = t == null || !podeLigar() ? null : t.getCallCapablePhoneAccounts();
    return l == null ? Collections.<PhoneAccountHandle>emptyList() : l;
  }

  /** O iPhone, nos rádios que o mostram ao Android. O cartão do próprio rádio também é um telefone, mas ligava com outro número. */
  private PhoneAccountHandle iphone() {
    for (PhoneAccountHandle h : telefones()) if (h.getComponentName().flattenToString().matches("(?i).*(bluetooth|hfp|headset).*")) return h;
    return null;
  }

  private static final String NOME_DE_TELEFONE = "(?i).*(bluetooth|btphone|dialer|phone|telecom|[._]bt).*";

  /** Pacote e o que faz com um número: DIAL ou CALL recebem-no; "" só abre. */
  private Map<String, String> appsDeTelefone() {
    PackageManager p = getPackageManager();
    Map<String, String> m = new LinkedHashMap<>();
    for (String a : new String[] {Intent.ACTION_DIAL, Intent.ACTION_CALL})
      for (ResolveInfo r : p.queryIntentActivities(new Intent(a, Uri.parse("tel:123")), 0))
        if (r.activityInfo.exported && !m.containsKey(r.activityInfo.packageName) && !"com.android.server.telecom".equals(r.activityInfo.packageName)) m.put(r.activityInfo.packageName, a);
    for (PackageInfo i : p.getInstalledPackages(0))
      if (i.packageName.matches(NOME_DE_TELEFONE) && !m.containsKey(i.packageName) && p.getLaunchIntentForPackage(i.packageName) != null) m.put(i.packageName, "");
    return m;
  }

  private String nomeDaApp(String pacote) {
    try { return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pacote, 0)).toString(); }
    catch (PackageManager.NameNotFoundException e) { return pacote; }
  }

  private void escolherAppDeChamadas() {
    final Map<String, String> m = appsDeTelefone();
    final List<String> pacotes = new ArrayList<>(m.keySet()), nomes = new ArrayList<>();
    pacotes.add(0, "");
    nomes.add(ServicoDoRadio.ha(this) ? "Automático (pelo iPhone)" : "Automático");
    for (String p : pacotes.subList(1, pacotes.size())) nomes.add(nomeDaApp(p) + (m.get(p).isEmpty() ? " (abre, com o número copiado)" : "") + "\n" + p);
    AlertDialog d = new AlertDialog.Builder(this).setTitle("App que faz a chamada")
        .setSingleChoiceItems(nomes.toArray(new String[0]), pacotes.indexOf(Leitura.notas(this).getString("app_que_liga", "")), (x, i) -> {
          Leitura.notas(this).edit().putString("app_que_liga", pacotes.get(i)).apply();
          x.dismiss();
          Toast.makeText(this, "As chamadas passam por: " + nomes.get(i).split("\n")[0], Toast.LENGTH_LONG).show();
        }).setNegativeButton("Cancelar", null).show();
    aumentar(d);
  }

  /** A app de Bluetooth do fabricante, quando só se deixa abrir; "" se não houver. */
  private String bluetoothDoRadio(Map<String, String> m) {
    for (Map.Entry<String, String> e : m.entrySet()) if (e.getValue().isEmpty() && e.getKey().matches("(?i).*([._]bt|bluetooth|btphone).*")) return e.getKey();
    return "";
  }

  private final android.os.Handler relogio = new android.os.Handler(android.os.Looper.getMainLooper());
  private BroadcastReceiver chamada;
  private final Runnable semResposta = () -> { largarChamada(); if (!isFinishing()) naoLigou("O rádio não confirmou a chamada", "Vê se o iPhone está a chamar. Se não estiver, tenta pela app Bluetooth do rádio."); };

  /** Pede a chamada ao serviço do rádio, que a faz pelo iPhone. false: não há serviço, ou o número tem sinais que ele não entende. */
  private boolean peloServico(String numero) {
    String n = ServicoDoRadio.limpo(numero);
    if (n == null || !ServicoDoRadio.ha(this)) return false;
    int e = ServicoDoRadio.estado(this);
    if (e != ServicoDoRadio.DESCONHECIDO && e < ServicoDoRadio.LIGADO) { naoLigou("O iPhone não está ligado ao rádio", "Liga o iPhone ao Bluetooth do rádio e tenta outra vez."); return true; }
    if (e >= ServicoDoRadio.A_CHAMAR) { Toast.makeText(this, "Já há uma chamada a decorrer.", Toast.LENGTH_LONG).show(); return true; }
    largarChamada();
    chamada = new BroadcastReceiver() {
      @Override public void onReceive(Context c, Intent i) {
        if (i.getIntExtra("current_state", 0) >= ServicoDoRadio.A_CHAMAR) largarChamada();
      }
    };
    ServicoDoRadio.ouvir(this, chamada);
    relogio.postDelayed(semResposta, 10000);
    Vigia.comecar(this);
    Vigia.pediu();
    ServicoDoRadio.ligar(this, n);
    Toast.makeText(this, "A ligar pelo iPhone…", Toast.LENGTH_LONG).show();
    return true;
  }

  private void escolherSom() {
    new AlertDialog.Builder(this).setTitle("Som das chamadas do iPhone")
        .setSingleChoiceItems(new String[] {"Passar logo para o Bluetooth do carro", "Deixar no rádio"}, Vigia.ligado(this) ? 0 : 1, (x, i) -> { Leitura.notas(this).edit().putBoolean("som_no_carro", i == 0).apply(); x.dismiss(); })
        .setNegativeButton("Fechar", null).show();
  }

  private void largarChamada() {
    relogio.removeCallbacks(semResposta);
    if (chamada != null) unregisterReceiver(chamada);
    chamada = null;
  }

  private void naoLigou(String titulo, String porque) {
    AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(titulo).setMessage(porque).setNegativeButton("Fechar", null);
    final Intent i = getPackageManager().getLaunchIntentForPackage("android.car.app.bt");
    if (i != null) b.setPositiveButton("Abrir o Bluetooth", (x, k) -> startActivity(i));
    aumentar(b.show());
  }

  /** Pela app escolhida; senão, pelo serviço do rádio; senão, liga logo se o iPhone for um telefone do Android; senão, abre o telefone do rádio com o número escrito. */
  private void ligar(String numero) {
    Uri tel = Uri.fromParts("tel", numero, null);
    String app = Leitura.notas(this).getString("app_que_liga", "");
    // marcar no telefone do Android ligava pelo cartão do rádio, com outro número
    if (app.isEmpty() && iphone() == null && peloServico(numero)) return;
    if (app.isEmpty() && iphone() == null) app = bluetoothDoRadio(appsDeTelefone());
    if (!app.isEmpty()) try {
      String modo = appsDeTelefone().get(app);
      if (modo != null && !modo.isEmpty()) { startActivity(new Intent(modo, tel).setPackage(app)); return; }
      if (modo != null) {
        ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("número", numero));
        Toast.makeText(this, "Número copiado: " + numero, Toast.LENGTH_LONG).show();
        startActivity(getPackageManager().getLaunchIntentForPackage(app));
        return;
      }
    } catch (RuntimeException e) { /* a app saiu ou não deixa; segue o caminho normal */ }
    try {
      PhoneAccountHandle h = iphone();
      if (h != null) { startActivity(new Intent(Intent.ACTION_CALL, tel).putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, h)); return; }
    } catch (RuntimeException e) { /* tenta a outra maneira */ }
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
    if (!a.isEnabled()) { avisar("Bluetooth desligado", "O Android diz que o Bluetooth está desligado. Se o iPhone está ligado ao rádio neste momento, o rádio usa um Bluetooth próprio, fechado às apps: entra na conta do Norteo."); return; }
    final List<BluetoothDevice> l = telemoveis();
    if (l.isEmpty()) { avisar("Nenhum telemóvel à vista", "O Android não conhece nenhum telemóvel emparelhado. Se o iPhone está ligado ao rádio neste momento, o rádio usa um Bluetooth próprio, fechado às apps: entra na conta do Norteo."); return; }
    if (l.size() == 1) { lerDe(l.get(0), false); return; }
    String[] nomes = new String[l.size()];
    for (int i = 0; i < nomes.length; i++) nomes[i] = nome(l.get(i));
    new AlertDialog.Builder(this).setTitle("Qual é o iPhone?").setItems(nomes, (d, i) -> lerDe(l.get(i), false)).show();
  }

  /** Ao abrir a app, atualiza sozinha: pela conta, se houver sessão, ou do iPhone que já foi lido por Bluetooth. */
  private void lerSozinha() {
    if (emFalta().length > 0) return;
    if (Conta.quem(this) != null) { if (!Conta.recente(this)) pelaConta(true); return; }
    if (Leitura.recente(this)) return;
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
        fim(e.getMessage(), null, ajuda + "\n\nSe voltar a falhar, entra na conta do Norteo.\n\n(" + e.getMessage() + ")", sozinha);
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

  // ---- versão nova da app ----
  private Button versao;
  private boolean aInstalar;
  private final BroadcastReceiver instalador = new BroadcastReceiver() {
    @Override public void onReceive(Context c, Intent i) {
      int r = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
      if (r == PackageInstaller.STATUS_PENDING_USER_ACTION) {
        Intent pedido = i.getParcelableExtra(Intent.EXTRA_INTENT);
        try { if (pedido != null) startActivity(pedido); return; } catch (RuntimeException e) { /* este rádio não tem o ecrã de instalar */ }
      }
      if (r == PackageInstaller.STATUS_SUCCESS || r == PackageInstaller.STATUS_FAILURE_ABORTED) return;
      avisar("Não deu para instalar", "O rádio recusou a versão nova. Instala-a pelo browser:\n" + Versao.endereco);
    }
  };

  private long vistoEm;
  private int calada;
  private boolean esperaAutorizacao;

  @Override protected void onResume() {
    super.onResume();
    // voltou das definições com a autorização dada: segue sem novo toque
    if (esperaAutorizacao) { esperaAutorizacao = false; if (Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls()) { verVersao(false); return; } }
    if (System.currentTimeMillis() - vistoEm < 60000) return;
    vistoEm = System.currentTimeMillis();
    verVersao(true);
  }

  /** O mesmo aviso do Norteo e da OnAir. "Agora não" cala-o para essa versão até a app ser reaberta. */
  private void haNova(final Versao v) {
    if (v.codigo == calada || isFinishing() || isDestroyed()) return;
    calada = v.codigo;
    aumentar(new AlertDialog.Builder(this).setTitle("Há uma versão nova").setMessage("Alô " + v.nome + ". Demora só uns segundos.")
        .setPositiveButton("Atualizar", (d, i) -> atualizarApp()).setNegativeButton("Agora não", null).show());
  }

  /** Ao abrir, só avisa; instalar é sempre a pedido. */
  private void verVersao(final boolean sozinha) {
    if (aInstalar) return;
    aInstalar = !sozinha;
    if (!sozinha) versao.setText("A procurar uma versão nova…");
    final Context c = getApplicationContext();
    new Thread(() -> {
      String m = null;
      Versao v = null;
      try {
        v = Versao.nova(c);
        if (!sozinha && v != null) {
          runOnUiThread(() -> versao.setText("A descarregar…"));
          v.instalar(c);
        } else if (!sozinha) m = "Já tens a versão mais recente.";
      } catch (IOException | RuntimeException e) { m = "Não deu para descarregar. Vê se o rádio tem internet e tenta outra vez daqui a uns minutos."; }
      final String mensagem = m;
      final Versao nova = v;
      runOnUiThread(() -> {
        if (!sozinha) aInstalar = false;
        else if (aInstalar) return;
        versao.setText(nova == null ? "Atualizar a app (" + Versao.minha(c).versionName + ")" : "Instalar a versão nova (" + nova.nome + ")");
        if (sozinha && nova != null) haNova(nova);
        if (!sozinha && mensagem != null) Toast.makeText(c, mensagem, Toast.LENGTH_LONG).show();
      });
    }).start();
  }

  private void atualizarApp() {
    if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
      Toast.makeText(this, "Autoriza o Alô a instalar e volta atrás.", Toast.LENGTH_LONG).show();
      esperaAutorizacao = true;
      try { startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()))); }
      catch (RuntimeException e) { avisar("Falta uma autorização", "Nas definições do rádio, deixa o Alô instalar aplicações desconhecidas."); }
      return;
    }
    verVersao(false);
  }

  // ---- estudar a app de Bluetooth do rádio ----
  private void estudar() {
    final AlertDialog espera = new AlertDialog.Builder(this).setTitle("A estudar o Bluetooth do rádio…").setMessage("A procurar as apps…\n").setNegativeButton("Fechar", null).show();
    aumentar(espera);
    final Context c = getApplicationContext();
    new Thread(() -> {
      String m, e = null;
      try { m = Estudo.fazer(c, p -> runOnUiThread(() -> espera.setMessage("A ler " + p + "\nPode demorar um minuto."))); }
      catch (Throwable x) { m = null; e = x.toString(); } // até a falta de memória tem de aparecer no ecrã
      final String s = m, erro = e;
      runOnUiThread(() -> {
        if (isFinishing() || isDestroyed() || !espera.isShowing()) return;
        espera.dismiss();
        if (erro != null) { avisar("Não deu para estudar", "Tira uma fotografia a isto:\n" + erro); return; }
        if (s == null) { avisar("Nada para estudar", "Não encontrei nenhuma app de Bluetooth do fabricante neste rádio."); return; }
        aumentar(new AlertDialog.Builder(this).setTitle("Bluetooth do rádio").setMessage(s).setPositiveButton("Enviar para o iPhone", (x, i) -> enviarEstudo()).setNeutralButton("Partilhar", (x, i) -> partilharEstudo()).setNegativeButton("Fechar", null).show());
      });
    }).start();
  }

  private void enviarEstudo() {
    if (Conta.quem(this) == null) { avisar("Falta entrar na conta", "No separador iPhone, toca em Entrar na conta. Depois estuda outra vez o Bluetooth."); return; }
    final AlertDialog espera = new AlertDialog.Builder(this).setTitle("A enviar para o iPhone…").setMessage("0%\nDeixa o Alô aberto até acabar.").setCancelable(false).show();
    aumentar(espera);
    final Context c = getApplicationContext();
    new Thread(() -> {
      String e = null;
      try { Conta.enviarEstudo(c, Estudo.zip(c), p -> runOnUiThread(() -> espera.setMessage(p + "\nDeixa o Alô aberto até acabar."))); }
      catch (Conta.Erro x) { e = Conta.explicar(x); }
      catch (Throwable x) { e = "Tira uma fotografia a isto:\n" + x; }
      final String erro = e;
      runOnUiThread(() -> {
        if (isFinishing() || isDestroyed()) return;
        espera.dismiss();
        if (erro == null) { avisar("Enviado", "No iPhone, abre o Alô › Definições › Ficheiro do rádio e toca em Descarregar."); return; }
        aumentar(new AlertDialog.Builder(this).setTitle("Não deu para enviar").setMessage(erro).setPositiveButton("Tentar outra vez", (x, i) -> enviarEstudo()).setNegativeButton("Fechar", null).show());
      });
    }).start();
  }

  private void partilharEstudo() {
    Intent i = new Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, Estudo.FICHEIRO).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    i.setClipData(ClipData.newRawUri("", Estudo.FICHEIRO)); // sem isto, a autorização de leitura não passa pela lista de apps
    try { startActivity(Intent.createChooser(i, "Enviar para")); }
    catch (RuntimeException e) { avisar("Não deu para partilhar", "Este rádio não tem apps para enviar ficheiros. Tira fotografias ao texto do estudo."); }
  }

  // ---- diagnóstico ----
  private void diagnostico() {
    new Thread(() -> {
      final String s = relatorio();
      Relatorio.enviar(this, "\n\n" + s);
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
      s.append(iphone() == null && ServicoDoRadio.ha(this) ? "Ligação direta pelo iPhone: sim, pelo serviço do rádio (estado " + ServicoDoRadio.estado(this) + ")\n" : iphone() == null ? "Ligação direta pelo iPhone: não disponível\n" : "Ligação direta pelo iPhone: sim\n");
      for (PhoneAccountHandle h : t) s.append("  linha: ").append(h.getComponentName().flattenToShortString()).append("\n");
      if (ServicoDoRadio.ha(this)) s.append(Relatorio.chamadas(this)).append("\n\nAPPS DE TELEFONE\n");
      Map<String, String> m = appsDeTelefone();
      if (m.isEmpty()) s.append("Nenhuma app aceita marcar números.\n");
      for (Map.Entry<String, String> e : m.entrySet()) s.append(nomeDaApp(e.getKey())).append(" (").append(e.getKey()).append("): ").append(e.getValue().isEmpty() ? "só abre" : "aceita números").append("\n");
      for (PackageInfo p : getPackageManager().getInstalledPackages(0)) if (p.packageName.matches(NOME_DE_TELEFONE) && !m.containsKey(p.packageName)) s.append("Outra: ").append(p.packageName).append("\n");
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
  private void aumentar(AlertDialog d) { GradientDrawable g = caixa(0xff2c2c2e); g.setCornerRadius(dp(26)); if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new InsetDrawable(g, dp(16))); TextView t = d.findViewById(android.R.id.message); if (t != null) { t.setTextSize(20); t.setTextIsSelectable(true); } }
  private void ocupado(boolean o) { aLer = o; ler.setEnabled(!o); receber.setEnabled(!o); entrar.setEnabled(!o); entrar.setAlpha(o ? .5f : 1); sair.setEnabled(!o && Conta.quem(this) != null); ler.setAlpha(o ? .5f : 1); receber.setAlpha(o ? .5f : 1); }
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

  @Override protected void onStart() { super.onStart(); Vigia.comecar(this); lerSozinha(); if (pagina == RECENTES) lerRecentes(tipoRecente); }

  @Override protected void onDestroy() { largarChamada(); unregisterReceiver(instalador); fecharRecebedor(); if (aLer) Leitura.largar(); super.onDestroy(); }
}
