package pt.contactos.carro;

import java.util.ArrayList;
import java.util.List;

final class Contacto {
  static final int TELEMOVEL = 2, CASA = 1, TRABALHO = 3, OUTRO = 7; // iguais aos de ContactsContract...Phone.TYPE_*
  String nome = "";
  final List<String> numeros = new ArrayList<>();
  final List<Integer> tipos = new ArrayList<>();
}
