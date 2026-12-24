package pt.contactos.carro;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcel;

/**
 * O serviço do fabricante que fala com o iPhone nestes rádios (android.car.service.bt).
 * Aceita um pedido de chamada com o número em tel: e anuncia, num aviso que fica guardado, o estado da ligação ao telemóvel.
 */
final class ServicoDoRadio {
  static final String PACOTE = "android.car.service.bt", LIGAR = "android.car.action.PHONE_TO_BT_CALL", ESTADO = "android.car.action.BT_HFP_STATE_CHANGED";
  /** Estados do serviço: 0 a arrancar, 1 sem telemóvel, 2 a ligar-se, 3 ligado, 4 a chamar, 5 a receber, 6 em conversa. */
  static final int DESCONHECIDO = -1, LIGADO = 3, A_CHAMAR = 4, A_RECEBER = 5;

  static boolean ha(Context c) {
    try { return c.getPackageManager().getApplicationInfo(PACOTE, 0).enabled; }
    catch (PackageManager.NameNotFoundException e) { return false; }
  }

  static int estado(Context c) {
    Intent i = c.registerReceiver(null, new IntentFilter(ESTADO));
    return i == null ? DESCONHECIDO : i.getIntExtra("current_state", DESCONHECIDO);
  }

  /** Só algarismos, com + no início; null se tiver outra coisa que o serviço deitaria fora, ligando para o número errado. */
  static String limpo(String numero) {
    String n = numero.replaceAll("[\\s()./\\-\\u00a0\\u200b-\\u200f\\u2010-\\u2015\\u202a-\\u202e\\u2060-\\u2069]", "");
    return n.matches("\\+?[0-9]+") ? n : null;
  }

  static void ligar(Context c, String limpo) { c.sendBroadcast(new Intent(LIGAR, Uri.fromParts("tel", limpo, null)).setPackage(PACOTE)); }

  private static final String CENTRAL = "android.car.server.ICarService";
  static final String TROCAR_SOM = "request.bt.voice_switch";
  static IBinder nosTestes;
  static volatile String porque = "";

  /** A central do fabricante, por onde passam os botões do ecrã de chamada. null se este rádio não a tiver ou não a deixar usar. */
  static IBinder central() {
    try {
      IBinder b = nosTestes != null ? nosTestes : (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "car");
      if (b == null) { porque = "não a vejo"; return null; }
      if (CENTRAL.equals(b.getInterfaceDescriptor())) return b;
      porque = "é outra: " + b.getInterfaceDescriptor(); return null;
    } catch (Exception e) { Throwable t = e.getCause() == null ? e : e.getCause(); porque = t.getClass().getSimpleName() + ": " + t.getMessage(); return null; }
  }

  /** O mesmo que tocar nas duas setas do ecrã de chamada: o rádio larga o som, e o iPhone passa-o para o Bluetooth do carro. Tocar outra vez desfaz. */
  static boolean trocarSom() { return mandar(TROCAR_SOM); }

  /** Só manda o som para fora do rádio; se já lá estiver, não faz nada. Serve quando não se sabe onde está. */
  static boolean largarSom() { return mandar("request.bt.voice_to_phone"); }

  private static boolean mandar(String pedido) {
    IBinder b = central();
    if (b == null) return false;
    Parcel p = Parcel.obtain();
    try {
      p.writeInterfaceToken(CENTRAL);
      p.writeString(pedido); p.writeInt(0); p.writeInt(0); p.writeString(null); p.writeInt(0); p.writeInt(0);
      return b.transact(6, p, null, IBinder.FLAG_ONEWAY);
    } catch (Exception e) { return false; }
    finally { p.recycle(); }
  }

  /** Onde está o som da chamada; -1 se o rádio não disser. Fora da chamada fica o último valor. */
  static final int NO_RADIO = 0, FORA_DO_RADIO = 1;
  static int som() { return inteiro("state.bt.voice_state"); }
  static int inteiro(String chave) { Bundle b = valor(chave, 2); return b == null ? -1 : b.getInt("value", -1); }
  /** O número que está a ligar, ou "". */
  static String numero() { return texto("state.bt.call_number"); }
  static String texto(String chave) { Bundle b = valor(chave, 6); String n = b == null ? null : b.getString("value"); return n == null ? "" : n; }

  /** Pergunta um valor à central, que o escreve no mesmo Bundle. tipo: 2 inteiro, 6 texto. */
  private static Bundle valor(String chave, int tipo) {
    IBinder b = central();
    if (b == null) return null;
    Parcel p = Parcel.obtain(), q = Parcel.obtain();
    try {
      Bundle x = new Bundle(); x.putString("key", chave); x.putInt("type", tipo);
      p.writeInterfaceToken(CENTRAL);
      p.writeString("request.dm.get_value"); p.writeInt(0); p.writeInt(0); p.writeString(null); p.writeInt(1); x.writeToParcel(p, 0); p.writeInt(0);
      if (!b.transact(5, p, q, 0)) return null;
      q.readException(); q.readInt();
      return q.readInt() == 0 ? null : Bundle.CREATOR.createFromParcel(q);
    } catch (Exception e) { return null; }
    finally { q.recycle(); p.recycle(); }
  }

  static void ouvir(Context c, BroadcastReceiver r) {
    if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(r, new IntentFilter(ESTADO), Context.RECEIVER_EXPORTED);
    else c.registerReceiver(r, new IntentFilter(ESTADO));
  }
}
