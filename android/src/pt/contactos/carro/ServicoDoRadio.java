package pt.contactos.carro;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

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

  static void ouvir(Context c, BroadcastReceiver r) {
    if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(r, new IntentFilter(ESTADO), Context.RECEIVER_EXPORTED);
    else c.registerReceiver(r, new IntentFilter(ESTADO));
  }
}
