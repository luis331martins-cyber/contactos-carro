#!/usr/bin/env python3
"""Cria o atalho Alô (por assinar). Uso: criar.py saida.shortcut
Lê os contactos, junta nomes e números num texto e grava-o na conta.
A chave não vai no ficheiro: o iPhone pede-a ao instalar."""
import plistlib, sys, uuid
O = '\ufffc'
u = lambda n: str(uuid.uuid5(uuid.NAMESPACE_URL, 'alo/' + n)).upper()
saida = lambda n, nome: {'Type': 'ActionOutput', 'OutputUUID': u(n), 'OutputName': nome}
item = {'Type': 'Variable', 'VariableName': 'Repeat Item'}
anexo = lambda v: {'Value': v, 'WFSerializationType': 'WFTextTokenAttachment'}
def texto(*partes):
    s, a = '', {}
    for p in partes:
        if isinstance(p, str): s += p
        else: a['{%d, 1}' % (len(s.encode('utf-16-le')) // 2)] = p; s += O
    return {'Value': {'string': s, 'attachmentsByRange': a}, 'WFSerializationType': 'WFTextTokenString'}
def campos(*l):
    r = []
    for chave, valor in l:
        d = isinstance(valor, list)
        r.append({'WFItemType': 1 if d else 0, 'WFKey': texto(chave),
                  'WFValue': {'Value': campos(*valor), 'WFSerializationType': 'WFDictionaryFieldValue'} if d else valor})
    return {'WFDictionaryFieldValueItems': r}
dic = lambda *l: {'Value': campos(*l), 'WFSerializationType': 'WFDictionaryFieldValue'}
def a(tipo, nome=None, **p):
    if nome: p['UUID'] = u(nome)
    return {'WFWorkflowActionIdentifier': 'is.workflow.actions.' + tipo, 'WFWorkflowActionParameters': p}
G = u('grupo')
acoes = [
    a('gettext', 'chave', WFTextActionText=''),
    a('detect.dictionary', 'dic', WFInput=anexo(saida('chave', 'Text'))),
    a('getvalueforkey', 'entrada', WFInput=anexo(saida('dic', 'Dictionary')), WFDictionaryKey='entrada'),
    a('getvalueforkey', 'destino', WFInput=anexo(saida('dic', 'Dictionary')), WFDictionaryKey='destino'),
    a('filter.contacts', 'contactos'),
    a('repeat.each', GroupingIdentifier=G, WFControlFlowMode=0, WFInput=anexo(saida('contactos', 'Contacts'))),
    a('properties.contacts', 'nome', WFInput=anexo(item), WFContentItemPropertyName='Name'),
    a('properties.contacts', 'numeros', WFInput=anexo(item), WFContentItemPropertyName='Phone Numbers'),
    a('gettext', 'linha', WFTextActionText=texto('@@', saida('nome', 'Name'), '\n', saida('numeros', 'Phone Numbers'))),
    a('repeat.each', 'lista', GroupingIdentifier=G, WFControlFlowMode=2),
    a('text.combine', 'tudo', text=anexo(saida('lista', 'Repeat Results')), WFTextSeparator='New Lines'),
    a('downloadurl', 'sessao', WFURL=texto(saida('entrada', 'Dictionary Value')), WFHTTPMethod='POST', ShowHeaders=False,
      WFHTTPBodyType='JSON', WFJSONValues=dic(('grant_type', texto('refresh_token')))),
    a('getvalueforkey', 'token', WFInput=anexo(saida('sessao', 'Contents of URL')), WFDictionaryKey='id_token'),
    a('downloadurl', 'envio', WFURL=texto(saida('destino', 'Dictionary Value')), WFHTTPMethod='PATCH', ShowHeaders=True,
      WFHTTPHeaders=dic(('Authorization', texto('Bearer ', saida('token', 'Dictionary Value')))),
      WFHTTPBodyType='JSON', WFJSONValues=dic(('fields', [('id', [('stringValue', texto('contactos'))]),
                                                         ('texto', [('stringValue', texto(saida('tudo', 'Combined Text')))])]))),
]
plistlib.dump({
    'WFWorkflowMinimumClientVersion': 900, 'WFWorkflowMinimumClientVersionString': '900', 'WFWorkflowClientVersion': '2302.0.4',
    'WFWorkflowIcon': {'WFWorkflowIconStartColor': 4292093695, 'WFWorkflowIconGlyphNumber': 59511},
    'WFWorkflowName': 'Alô', 'WFWorkflowTypes': [], 'WFWorkflowInputContentItemClasses': [], 'WFWorkflowOutputContentItemClasses': [],
    'WFWorkflowHasOutputFallback': False, 'WFWorkflowHasShortcutInputVariables': False,
    'WFWorkflowImportQuestions': [{'ActionIndex': 0, 'Category': 'Parameter', 'ParameterKey': 'WFTextActionText',
                                   'DefaultValue': '', 'Text': 'Cola aqui a chave que copiaste no Alô'}],
    'WFWorkflowActions': acoes}, open(sys.argv[1], 'wb'), fmt=plistlib.FMT_BINARY)
