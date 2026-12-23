package pt.contactos.carro;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.os.Parcel;

/**
 * O serviço do fabricante que fala com o iPhone nestes rádios (android.car.service.bt).
 * Aceita um pedido de chamada com o número em tel: e anuncia, num aviso que fica guardado, o estado da ligação ao telemóvel.
 */
final class ServicoDoRadio {
  static final String PACOTE = "android.car.service.bt", LIGAR = "android.car.action.PHONE_TO_BT_CALL", ESTADO = "android.car.action.BT_HFP_STATE_CHANGED";
  /** Estados do serviço: 0 a arrancar, 1 sem telemóvel, 2 a ligar-se, 3 ligado, 4 a chamar, 5 a receber, 6 em conversa. */
  static final int DESCONHECIDO = -1, LIGADO = 3, A_CHAMAR = 4;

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

  /** A central do fabricante, por onde passam os botões do ecrã de chamada. null se este rádio não a tiver ou não a deixar usar. */
  static IBinder central() {
    try {
      IBinder b = nosTestes != null ? nosTestes : (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "car");
      return b != null && CENTRAL.equals(b.getInterfaceDescriptor()) ? b : null;
    } catch (Exception e) { return null; }
  }

  /** O mesmo que tocar nas duas setas do ecrã de chamada: o rádio larga o som, e o iPhone passa-o para o Bluetooth do carro. Tocar outra vez desfaz. */
  static boolean trocarSom() {
    IBinder b = central();
    if (b == null) return false;
    Parcel p = Parcel.obtain();
    try {
      p.writeInterfaceToken(CENTRAL);
      p.writeString(TROCAR_SOM); p.writeInt(0); p.writeInt(0); p.writeString(null); p.writeInt(0); p.writeInt(0);
      return b.transact(6, p, null, IBinder.FLAG_ONEWAY);
    } catch (Exception e) { return false; }
    finally { p.recycle(); }
  }

  static void ouvir(Context c, BroadcastReceiver r) {
    if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(r, new IntentFilter(ESTADO), Context.RECEIVER_EXPORTED);
    else c.registerReceiver(r, new IntentFilter(ESTADO));
  }
}
