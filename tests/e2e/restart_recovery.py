"""Two-phase recovery check; run only against an isolated database.

Prepare spends 100 simulated XAF. Restart the backend, then run check.
"""
import argparse
import json
import uuid
from pathlib import Path
from urllib.parse import urlencode
from urllib.request import Request, urlopen

parser = argparse.ArgumentParser()
parser.add_argument('phase', choices=['prepare', 'check'])
parser.add_argument('--base-url', default='http://localhost:18080')
parser.add_argument('--evidence', default='docs/results/functional/restart-recovery.json')
args = parser.parse_args()

def get(path):
    with urlopen(args.base_url + path, timeout=15) as response:
        return json.load(response)

def send(payload):
    request = Request(args.base_url + '/api/ussd', data=urlencode(payload).encode(),
                      headers={'Content-Type': 'application/x-www-form-urlencoded'})
    with urlopen(request, timeout=15) as response:
        return response.read().decode()

evidence = Path(args.evidence)
if args.phase == 'prepare':
    account = next(a for a in get('/api/demo/accounts') if a['phoneNumber'] == '+237671000003')
    assert account['balanceXaf'] >= 100
    payload = dict(sessionId=str(uuid.uuid4()), phoneNumber=account['phoneNumber'], serviceCode='*123#', text='')
    for text in ['', '1', '1*1', '1*1*100', '1*1*100*1']:
        payload['text'] = text
        result = send(payload)
    after = get('/api/demo/accounts/' + account['id'])
    assert result.startswith('END Simulated purchase successful')
    assert after['balanceXaf'] == account['balanceXaf'] - 100
    evidence.parent.mkdir(parents=True, exist_ok=True)
    evidence.write_text(json.dumps(dict(payload=payload, accountId=account['id'], response=result,
        balanceBefore=account['balanceXaf'], balanceAfter=after['balanceXaf'], verifiedAfterRestart=False), indent=2))
    print('Prepared purchase. Restart the isolated backend before running check.')
else:
    data = json.loads(evidence.read_text())
    assert send(data['payload']) == data['response'], 'Stored response changed after restart'
    assert get('/api/demo/accounts/' + data['accountId'])['balanceXaf'] == data['balanceAfter'], 'Duplicate deduction'
    records = get('/api/demo/accounts/' + data['accountId'] + '/purchases')
    assert sum(record['responseText'] == data['response'] for record in records) == 1
    data['verifiedAfterRestart'] = True
    evidence.write_text(json.dumps(data, indent=2))
    print('Verified: identical stored receipt and no duplicate deduction after backend restart.')
