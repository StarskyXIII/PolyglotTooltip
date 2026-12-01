import {Bridge} from '../name-audit/runner/bridge.mjs';

const [port, method, json = '{}'] = process.argv.slice(2);
const bridge = await Bridge.connect(Number(port));
try {
  const timeout = ['probe.nameExport', 'probe.consistency'].includes(method) ? 605000 : 125000;
  console.log(JSON.stringify(await bridge.call(method, JSON.parse(json), timeout), null, 2));
} finally {
  bridge.close();
}
