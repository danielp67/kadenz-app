#!/usr/bin/env python3
"""Contrôle des traductions : compare chaque langue à l'anglais (values/strings.xml) : mêmes clés, mêmes variables %1$s/%d, pluriels valides, tableaux complets.
Usage : python3 tools/check_strings.py"""
import re,glob,os,sys
import xml.dom.minidom as md
RES=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','app','src','main','res')
PLURALS={'en':{'one','other'},'fr':{'one','many','other'},'es':{'one','many','other'},'it':{'one','many','other'},'pt':{'one','many','other'},
         'ru':{'one','few','many','other'},'zh':{'other'},'pa':{'one','other'}}
def load(folder):
    d=md.parse(os.path.join(RES,folder,'strings.xml')); S={};P={};A={}
    for n in d.getElementsByTagName('string'): S[n.getAttribute('name')]=''.join(c.data for c in n.childNodes)
    for n in d.getElementsByTagName('plurals'): P[n.getAttribute('name')]={i.getAttribute('quantity'):''.join(c.data for c in i.childNodes) for i in n.getElementsByTagName('item')}
    for n in d.getElementsByTagName('string-array'): A[n.getAttribute('name')]=[''.join(c.data for c in i.childNodes) for i in n.getElementsByTagName('item')]
    return S,P,A
def holders(v): return sorted(re.findall(r'%(?:\d\$)?[0-9]*[sd]',v))
en=load('values'); math=set(re.findall(r'name="(\w+)"',open(RES+'/values/rules_math.xml',encoding='utf-8').read()))
full={'values-fr':'fr','values-es':'es','values-it':'it','values-pt':'pt','values-ru':'ru','values-zh-rCN':'zh','values-pa':'pa'}
regional=['values-en-rGB','values-en-rAU','values-fr-rCA','values-b+es+419','values-es-rUS','values-pt-rPT']
bad=0
def err(msg):
    global bad; bad+=1; print('  ✗',msg)
for folder,lang in full.items():
    if not os.path.exists(os.path.join(RES,folder,'strings.xml')): print('(absent)',folder); continue
    S,P,A=load(folder)
    miss=set(en[0])-set(S)-{'app_name'}; extra=set(S)-set(en[0])
    print(folder,len(S),'chaînes'); 
    if miss: err('clés manquantes: '+', '.join(sorted(miss)))
    if extra: err('clés en trop: '+', '.join(sorted(extra)))
    for k,v in S.items():
        if k in en[0] and holders(v)!=holders(en[0][k]): err(f'variables différentes dans {k}: {holders(v)} vs {holders(en[0][k])}')
        if k in en[0] and v.strip()=='' : err('vide: '+k)
    for k in en[1]:
        if k not in P: err('pluriel manquant '+k)
        else:
            if set(P[k])!=PLURALS[lang]: err(f'pluriel {k}: {sorted(P[k])} attendu {sorted(PLURALS[lang])}')
            for q,v in P[k].items():
                if holders(v)!=['%d']: err(f'pluriel {k}.{q} doit contenir %d')
    for k in en[2]:
        if k not in A or len(A[k])!=len(en[2][k]): err('tableau incomplet '+k)
for folder in regional:
    if not os.path.exists(os.path.join(RES,folder,'strings.xml')): print('(absent)',folder); continue
    S,P,A=load(folder)
    print(folder,len(S),'surcharges')
    for k,v in S.items():
        if k not in en[0]: err(f'{folder}: clé inconnue {k}')
        elif holders(v)!=holders(en[0][k]): err(f'{folder}: variables différentes dans {k}')
print('\nRÉSULTAT:', 'OK, aucune erreur' if bad==0 else f'{bad} erreur(s)')
sys.exit(1 if bad else 0)
