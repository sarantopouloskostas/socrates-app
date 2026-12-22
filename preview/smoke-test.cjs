const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const html = fs.readFileSync(path.join(__dirname, 'index.html'), 'utf8');
const script = html.match(/<script>([\s\S]*?)<\/script>/)[1];
const nodes = {
  '#screen': { innerHTML: '', className: '' },
  '#nav': { style: {}, innerHTML: '' },
  '#digits': { textContent: '' },
  '#feedback': { hidden: true, textContent: '' },
  '#distraction-name': { value: '', focus() {} },
  '#name-error': { textContent: '' },
  '#pause-fill': { style: {} },
  '#pause-text': { textContent: '' },
  '#conscious-actions': { hidden: true },
  '.clock': { style: { setProperty() {} } }
};
let click;
let clipboard = '';
const rootClasses = new Set();
const context = {
  document: {
    documentElement: {
      classList: {
        toggle(cls, force) { if (force) rootClasses.add(cls); else rootClasses.delete(cls); }
      }
    },
    querySelector: key => nodes[key],
    addEventListener: (type, handler) => { if (type === 'click') click = handler; }
  },
  localStorage: { getItem: () => null, setItem() {} },
  navigator: { clipboard: { writeText: async text => { clipboard = text; } } },
  setInterval: () => 1,
  clearInterval() {},
  setTimeout: () => 1,
  clearTimeout() {},
  confirm: () => true
};
vm.runInNewContext(script, context);

async function act(action) {
  const button = {
    dataset: { action },
    setAttribute() {},
    removeAttribute() {}
  };
  await click({ target: { closest: () => button } });
  return button;
}

async function test() {
  const screen = () => nodes['#screen'].innerHTML;
  assert.match(screen(), /Εστίασε για 25 λεπτά χωρίς περισπασμούς/);
  assert.match(screen(), /25:00/);
  await act('demo:boredom');
  assert.match(screen(), /παραδοτέο/);
  await act('begin');
  assert.match(screen(), /Όρισε τον ημερήσιο στόχο σου/);
  await act('goal:work');
  await act('onboard');
  assert.match(screen(), /Ξεκίνα τα πρώτα σου 25 λεπτά/);
  await act('go:focus');
  assert.match(screen(), /Ξεκίνα συνεδρία εστίασης/);
  await act('distractions-toggle');
  assert.match(screen(), /aria-expanded="true"/);
  await act('distraction-toggle:0');
  assert.match(screen(), /Instagram/);
  assert.match(screen(), /data-action="distraction-toggle:0" aria-pressed="true"/);
  nodes['#distraction-name'].value = 'instagram';
  await act('distraction-add');
  assert.match(nodes['#name-error'].textContent, /υπάρχει ήδη/);
  await act('start');
  assert.match(screen(), /Διακοπή συνεδρίας/);
  assert.match(screen(), /Μπλοκάρισμα ενεργό τώρα/);
  await act('simulate-block');
  assert.match(screen(), /Μια στιγμή πριν το Instagram/);
  assert.match(screen(), /Χρειάζομαι 2 λεπτά συνειδητά/);
  await act('conscious-pass');
  assert.match(nodes['#feedback'].textContent, /2 συνειδητά λεπτά/);
  assert.match(screen(), /Διακοπή συνεδρίας/);
  await act('stop');
  assert.match(screen(), /Τι διέκοψε τη συγκέντρωσή σου/);
  await act('reason:anxiety');
  assert.match(nodes['#feedback'].textContent, /Αποθηκεύτηκε/);
  await act('go:recap');
  assert.match(screen(), /Ανασκόπηση εβδομάδας/);
  const copy = await act('copy');
  assert.match(clipboard, /λεπτά εστίασης/);
  assert.equal(copy.textContent, 'Αντιγράφηκε');
  await act('go:focus');
  await act('distractions-toggle');
  await act('distraction-toggle:0');
  assert.match(screen(), /data-action="distraction-toggle:0" aria-pressed="false"/);
  await act('start');
  await act('stop');
  assert.match(screen(), /Παράλειψη/);
  await act('skip');
  assert.match(screen(), /Ξεκίνα τα πρώτα σου 25 λεπτά|Απομένουν/);
  await act('go:focus');
  await act('tech:deep');
  assert.match(screen(), /Προσαρμοσμένη διάρκεια/);
  await act('premium');
  await act('tech:deep');
  assert.match(screen(), /50 λεπτά/);
  await act('go:settings');
  assert.match(screen(), /Βραδινή λειτουργία/);
  await act('dark');
  assert.equal(rootClasses.has('dark'), true);
  await act('go:circle');
  assert.match(screen(), /Εξεταστική Squad/);
  assert.match(screen(), /Εβδομαδιαία αποστολή παρέας/);
  await act('cheer:f1');
  assert.match(nodes['#feedback'].textContent, /Μαζί σου/);
  console.log('Preview smoke test passed');
}
test().catch(error => { console.error(error); process.exitCode = 1; });
