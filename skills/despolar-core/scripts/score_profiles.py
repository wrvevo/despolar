#!/usr/bin/env python3
"""Simulador determinístico de alertas por perfil.

IMPORTANTE: assume que a coluna `verified_false_posts` foi apurada fora deste script;
NÃO verifica evidência nem autentica fontes. Dados fictícios são demonstração.
"""
import csv, json, sys, argparse


def evaluate(profile, threshold=10.0, min_sample=20, min_coverage=60.0):
    n = int(profile['checked_factual_posts'])
    f = int(profile['verified_false_posts'])
    accessible = int(profile['accessible_posts'])
    review = profile['evidence_review_status']
    if min(n, f, accessible) < 0 or f > n or n > accessible:
        raise ValueError('Esperado 0 <= falsos <= posts verificados <= posts acessíveis')
    if review not in {'REVIEWED', 'UNREVIEWED'}:
        raise ValueError('evidence_review_status deve ser REVIEWED ou UNREVIEWED')
    rate = round(100*f/n, 4) if n else None
    coverage = round(100*n/accessible, 4) if accessible else None
    if n == 0:
        status = 'NO_DATA'
    elif n < min_sample:
        status = 'PRELIMINARY'
    elif coverage is None or coverage < min_coverage:
        status = 'LIMITED_COVERAGE'
    elif review != 'REVIEWED':
        status = 'EVIDENCE_REVIEW'
    elif rate > threshold:
        status = 'ABOVE_THRESHOLD_REVIEWED'
    else:
        status = 'WITHIN_THRESHOLD'
    return {
        'profile_id': str(profile['profile_id']),
        'account_label': profile.get('account_label',''),
        'window': profile.get('window','30d'),
        'accessible_posts': accessible,
        'checked_factual_posts': n,
        'verified_false_posts': f,
        'false_rate_percent': rate,
        'coverage_percent': coverage,
        'threshold_percent': threshold,
        'status': status,
        'evidence_review_status': review,
        'data_provenance': profile.get('data_provenance','INPUT_ASSERTED_NOT_INDEPENDENTLY_VERIFIED'),
        'notes': ['Esta rotina pontua contagens fornecidas; não verifica fatos ou evidências.']
    }


def main():
    p=argparse.ArgumentParser()
    p.add_argument('csv_file')
    p.add_argument('--threshold',type=float,default=10)
    p.add_argument('--min-sample',type=int,default=20)
    p.add_argument('--min-coverage',type=float,default=60)
    args=p.parse_args()
    if not 0 <= args.threshold <= 100 or not 0 <= args.min_coverage <= 100 or args.min_sample < 1:
        p.error('Parâmetros inválidos')
    with open(args.csv_file,encoding='utf-8-sig',newline='') as handle:
        rows=list(csv.DictReader(handle))
    print(json.dumps([evaluate(row,args.threshold,args.min_sample,args.min_coverage) for row in rows],ensure_ascii=False,indent=2))


if __name__ == '__main__': main()
