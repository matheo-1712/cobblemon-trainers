const { test } = require('node:test');
const assert = require('node:assert/strict');
const { editor } = require('./helpers.cjs');

test('trainer validation catches reserved paths, bad gimmicks and unqualified rewards', () => {
  const { Validate } = editor(['validate']);
  const found = Validate.file({ kind: 'trainer', path: 'league/category', doc: {
    battle: { gimmicks: ['dynamax'] }, rewards: [{ item: 'diamond' }]
  } });
  assert.equal(found.filter(message => message.level === 'error').length, 3);
});

test('valid partial trainers and intros require no registry access', () => {
  const { Validate } = editor(['validate']);
  for (const kind of ['trainer', 'intro']) {
    assert.equal(Validate.file({ kind, path: 'sample', doc: {} }).filter(message => message.level === 'error').length, 0);
  }
});

test('reward validation accepts item components while checking the namespaced item ID', () => {
  const { Validate } = editor(['validate']);
  const found = Validate.file({ kind: 'trainer', path: 'erika', doc: {
    rewards: [{ item: 'minecraft:diamond_sword[minecraft:damage=7]' }]
  } });
  assert.equal(found.filter(message => message.level === 'error').length, 0);
});

test('pack validation detects overwrite and missing translations in one key scan', () => {
  const { Validate } = editor(['validate']);
  let scans = 0;
  const found = Validate.pack({ namespace: 'pack', packOrder: '', files: [
    { kind: 'trainer', path: 'erika' }, { kind: 'trainer', path: 'erika' }
  ], lang: { fr_fr: { 'trainer.erika': 'Érika' }, en_us: {} }, usedKeys() {
    scans++;
    return ['trainer.erika', 'trainer.missing'];
  } });
  assert.equal(scans, 1);
  assert.ok(found.some(message => message.level === 'error' && message.en.includes('overwrites')));
  assert.ok(found.some(message => message.level === 'warn' && message.en.includes('no text')));
});

test('a cooldown is a duration, and gives alreadyDefeated a moment to be said', () => {
  const { Validate } = editor(['validate']);
  const levels = progress => Validate.file({ kind: 'trainer', path: 'erika', doc: {
    team: ['Pikachu'], messages: { alreadyDefeated: 'Not today.' }, progress
  } }).map(message => message.level);
  assert.deepEqual([...levels({ cooldown: '1d12h' })], []);
  assert.deepEqual([...levels({ cooldown: '24' })], ['error', 'warn']);
  assert.deepEqual([...levels({ cooldown: '24h', rematch: 'never' })], ['warn']);
  assert.deepEqual([...levels({})], ['warn']);
});

test('a team pool counts towards the team and is flagged when it changes nothing', () => {
  const { Validate } = editor(['validate']);
  const levels = doc => [...Validate.file({ kind: 'trainer', path: 'erika', doc }).map(message => message.level)];
  const pokemon = ['Pikachu', 'Eevee', 'Snorlax'];
  assert.deepEqual(levels({ teamPool: { count: 2, pokemon }, battle: { format: 'doubles' } }), []);
  assert.deepEqual(levels({ team: ['Mew'], teamPool: { count: 3, pokemon } }), ['warn']);
  assert.deepEqual(levels({ team: ['Mew'], teamPool: { count: 1 } }), ['warn']);
  assert.deepEqual(levels({ teamPool: { count: 1, pokemon }, battle: { format: 'doubles' } }), ['error']);
  assert.deepEqual(levels({ teams: [{ maxLevel: 10, teamPool: { count: 1, pokemon } }], team: ['Mew'] }), []);
  assert.deepEqual(levels({ team: ['Mew'], teamPool: { count: 1, pokemon: ['Pikachu', ''] } }), ['error']);
});

test('rules on the player team are checked for what they cannot mean', () => {
  const { Validate } = editor(['validate']);
  const levels = team => [...Validate.file({ kind: 'trainer', path: 'erika', doc: { team: ['Pikachu'], requires: { team } } })
    .map(message => message.level)];
  assert.deepEqual(levels({ maxLevel: 50, allowedLabels: ['gen1'], bannedLabels: ['Legendary'], heal: 'both' }), []);
  assert.deepEqual(levels({ maxLevel: 0 }), ['error']);
  assert.deepEqual(levels({ allowedLabels: ['gen1'], bannedLabels: ['gen1'] }), ['warn']);
  assert.deepEqual(levels({ bannedLabels: ['legendery'] }), ['info']);
  assert.deepEqual(levels({ heal: 'always' }), ['warn']);
});

test('a shoulder and a mount take a Pokémon, not a namespaced item', () => {
  const { Validate } = editor(['validate']);
  const errors = cosmetics => Validate.file({ kind: 'trainer', path: 'erika', doc: { team: ['Pikachu'], cosmetics } })
    .filter(message => message.level === 'error').length;
  assert.equal(errors({ leftShoulder: 'mimikyu shiny=true', rightShoulder: 'joltik', mount: 'arcanine' }), 0);
  assert.equal(errors({ head: 'diamond_helmet' }), 1);
});
