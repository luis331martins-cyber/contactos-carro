package pt.contactos.carro;

import android.content.ContentProviderOperation;
import android.content.ContentResolver;
import android.database.Cursor;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.CommonDataKinds.StructuredName;
import android.provider.ContactsContract.Data;
import android.provider.ContactsContract.RawContacts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** A agenda do Android, que é onde as outras apps procuram contactos. Só mexe nos que esta app lá pôs (SOURCE_ID "iphone-..."). */
final class Agenda {
  static final String IMPORTADOS = "importados por esta app";
  private static final String MARCA = "iphone-";
  private final ContentResolver r;
  Agenda(ContentResolver r) { this.r = r; }

  /** Quantos contactos há por conta; null se o rádio não tiver agenda. */
  Map<String, Integer> porConta() {
    try (Cursor c = r.query(RawContacts.CONTENT_URI, new String[] {RawContacts.ACCOUNT_TYPE, RawContacts.SOURCE_ID}, RawContacts.DELETED + "=0", null, null)) {
      if (c == null) return null;
      Map<String, Integer> m = new TreeMap<>();
      while (c.moveToNext()) {
        String s = c.getString(1), conta = s != null && s.startsWith(MARCA) ? IMPORTADOS : c.getString(0) == null ? "só no rádio" : c.getString(0);
        Integer n = m.get(conta);
        m.put(conta, n == null ? 1 : n + 1);
      }
      return m;
    }
  }

  /** {nome, número} por ordem alfabética. */
  List<String[]> lista() {
    List<String[]> l = new ArrayList<>();
    try (Cursor c = r.query(Phone.CONTENT_URI, new String[] {Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC")) {
      while (c != null && c.moveToNext()) if (c.getString(1) != null) l.add(new String[] {c.getString(0) == null ? c.getString(1) : c.getString(0), c.getString(1)});
    }
    return l;
  }

  /** Grava os novos e só depois apaga os da importação anterior: se falhar a meio, os antigos ficam. */
  void substituir(List<Contacto> novos) throws Exception {
    String lote = MARCA + java.util.UUID.randomUUID() + "-"; // a hora não chega: duas gravações seguidas podiam ficar com a mesma
    try {
      ArrayList<ContentProviderOperation> ops = new ArrayList<>();
      for (int i = 0; i < novos.size(); i++) {
        Contacto c = novos.get(i);
        int base = ops.size();
        ops.add(ContentProviderOperation.newInsert(RawContacts.CONTENT_URI).withValue(RawContacts.ACCOUNT_TYPE, null).withValue(RawContacts.ACCOUNT_NAME, null)
            .withValue(RawContacts.SOURCE_ID, lote + i).withYieldAllowed(true).build());
        ops.add(ContentProviderOperation.newInsert(Data.CONTENT_URI).withValueBackReference(Data.RAW_CONTACT_ID, base)
            .withValue(Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE).withValue(StructuredName.DISPLAY_NAME, c.nome).build());
        for (int k = 0; k < c.numeros.size(); k++)
          ops.add(ContentProviderOperation.newInsert(Data.CONTENT_URI).withValueBackReference(Data.RAW_CONTACT_ID, base)
              .withValue(Data.MIMETYPE, Phone.CONTENT_ITEM_TYPE).withValue(Phone.NUMBER, c.numeros.get(k)).withValue(Phone.TYPE, c.tipos.get(k)).build());
        if (ops.size() >= 300 || i == novos.size() - 1) { r.applyBatch(ContactsContract.AUTHORITY, ops); ops.clear(); }
      }
    } catch (Exception e) {
      try { r.delete(RawContacts.CONTENT_URI, RawContacts.SOURCE_ID + " LIKE ?", new String[] {lote + "%"}); } catch (RuntimeException x) { /* conta o primeiro erro */ }
      throw e;
    }
    r.delete(RawContacts.CONTENT_URI, RawContacts.SOURCE_ID + " LIKE ? AND " + RawContacts.SOURCE_ID + " NOT LIKE ?", new String[] {MARCA + "%", lote + "%"});
  }

  int apagarImportados() { return r.delete(RawContacts.CONTENT_URI, RawContacts.SOURCE_ID + " LIKE ?", new String[] {MARCA + "%"}); }
}
