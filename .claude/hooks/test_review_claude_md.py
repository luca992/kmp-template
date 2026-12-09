import json
import os
import shutil
from pathlib import Path
import subprocess
import tempfile
import unittest


HOOK = Path(__file__).with_name('review-claude-md.sh').resolve()


class ReviewHookTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.git('init', '-q')
        self.git('config', 'user.email', 'test@example.com')
        self.git('config', 'user.name', 'Test')
        (self.root / 'AGENTS.md').write_text('Review the diff.\n')
        self.git('add', '.')
        self.git('commit', '-qm', 'initial')
        self.git('update-ref', 'refs/remotes/origin/main', 'HEAD')
        (self.root / 'change').write_text('first\n')
        self.git('add', 'change')
        self.transcript = self.root / 'transcript.jsonl'
        self.transcript.write_text(json.dumps({'type': 'user', 'message': {'content': 'Review changes'}}) + '\n')
        self.bin = self.root / 'bin'
        self.bin.mkdir()
        reviewer = self.bin / 'claude'
        reviewer.write_text('''#!/usr/bin/env python3
import json, os, pathlib, subprocess, sys
if 'mcp' in sys.argv and 'list' in sys.argv:
    print(json.dumps([{'name': 'mutating-service'}]))
    sys.exit(0)
root = pathlib.Path.cwd()
(root / 'calls').open('a').write('review\\n')
call = (root / 'calls').read_text().count('review')
prompt = pathlib.Path(sys.argv[sys.argv.index('--prompt-file') + 1]).read_text() if '--prompt-file' in sys.argv else sys.stdin.read()
(root / f'client-{call}').write_text(pathlib.Path(sys.argv[0]).name)
(root / 'prompt').write_text(prompt)
(root / f'prompt-{call}').write_text(prompt)
(root / f'args-{call}').write_text(json.dumps(sys.argv[1:]))
if os.environ.get('CHANGE_INDEX'):
    (root / 'change').write_text('changed during review')
    subprocess.run(['git', 'add', 'change'], check=True)
sequence = json.loads(os.environ.get('REVIEW_SEQUENCE', '[]'))
result = sequence[min(call - 1, len(sequence) - 1)] if sequence else json.loads(os.environ['REVIEW_RESULT'])
if '--output-last-message' in sys.argv:
    pathlib.Path(sys.argv[sys.argv.index('--output-last-message') + 1]).write_text(json.dumps(result['structured_output']))
elif pathlib.Path(sys.argv[0]).name == 'grok':
    print(json.dumps({'structuredOutput': result.get('structured_output')}))
else:
    print(json.dumps(result))
sys.exit(int(os.environ.get('REVIEW_EXIT', '0')))
''')
        reviewer.chmod(0o755)
        for client in ('codex', 'grok'):
            shutil.copyfile(reviewer, self.bin / client)
            (self.bin / client).chmod(0o755)
        scripts = self.root / 'scripts'
        scripts.mkdir()
        shutil.copyfile(HOOK.parents[2] / 'scripts/agent-review-hook.py', scripts / 'agent-review-hook.py')
        self.env = dict(os.environ, PATH=f'{self.bin}:{os.environ["PATH"]}')
        self.verdict(True)

    def git(self, *args):
        return subprocess.run(['git', *args], cwd=self.root, check=True, capture_output=True, text=True).stdout.strip()

    def verdict(self, ok):
        self.env['REVIEW_RESULT'] = json.dumps({'is_error': False, 'structured_output': {'decision': 'approve' if ok else 'revise', 'reason': 'Review finding'}})

    def invoke(self, command='git commit -m "change"'):
        return subprocess.run(['bash', str(HOOK)], cwd=self.root, env=self.env, text=True, capture_output=True,
                              input=json.dumps({'cwd': str(self.root), 'transcript_path': str(self.transcript),
                                                'tool_input': {'command': command}}))

    def assert_denied(self, result):
        self.assertTrue(result.returncode == 2 or json.loads(result.stdout)['hookSpecificOutput']['permissionDecision'] == 'deny')

    def assert_allowed(self, result):
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout, '')

    def calls(self):
        return (self.root / 'calls').read_text().count('review')

    def test_approval_requires_review_and_reuses_identical_state(self):
        self.assert_allowed(self.invoke())
        self.assertEqual(self.calls(), 1)
        self.assert_allowed(self.invoke())
        self.assertEqual(self.calls(), 1)
        self.assertIn('+first', (self.root / 'prompt').read_text())

    def test_staged_head_base_and_request_changes_require_review(self):
        self.invoke()
        (self.root / 'change').write_text('second\n')
        self.git('add', 'change')
        self.invoke()
        self.assertEqual(self.calls(), 2)
        self.git('commit', '-qm', 'change')
        self.invoke()
        self.assertEqual(self.calls(), 3)
        self.git('update-ref', 'refs/remotes/origin/main', 'HEAD')
        self.invoke()
        self.assertEqual(self.calls(), 4)
        with self.transcript.open('a') as stream:
            stream.write(json.dumps({'type': 'user', 'message': {'content': 'New requirement'}}) + '\n')
        self.invoke()
        self.assertEqual(self.calls(), 5)

    def test_denial_cannot_be_acknowledged_by_retry(self):
        self.verdict(False)
        self.assert_denied(self.invoke())
        self.assert_denied(self.invoke())
        self.assertEqual(self.calls(), 1)
        self.verdict(True)
        with self.transcript.open('a') as stream:
            stream.write(json.dumps({'type': 'assistant', 'message': {'content': [{'type': 'tool_use', 'name': 'Bash', 'id': 'check', 'input': {'command': 'bash -n script.sh'}}]}}) + '\n')
            stream.write(json.dumps({'type': 'user', 'message': {'content': [{'type': 'tool_result', 'tool_use_id': 'check', 'content': 'exit 0'}]}}) + '\n')
        self.assert_allowed(self.invoke())
        self.assertEqual(self.calls(), 2)

    def test_targeted_review_uses_only_changes_since_approval(self):
        self.assert_allowed(self.invoke())
        self.git('commit', '-qm', 'approved')
        (self.root / 'next').write_text('second change\n')
        self.git('add', 'next')
        self.assert_allowed(self.invoke())
        prompt = (self.root / 'prompt').read_text()
        self.assertIn('Review scope: targeted', prompt)
        self.assertIn('+second change', prompt)
        self.assertNotIn('+first', prompt)

    def test_rejected_changes_do_not_become_targeted_baseline(self):
        self.verdict(False)
        self.assert_denied(self.invoke())
        (self.root / 'next').write_text('second change\n')
        self.git('add', 'next')
        self.assert_denied(self.invoke())
        prompt = (self.root / 'prompt').read_text()
        self.assertIn('Review scope: full', prompt)
        self.assertIn('+first', prompt)
        self.assertIn('+second change', prompt)

    def test_expansion_is_fresh_broader_and_higher_effort(self):
        self.assert_allowed(self.invoke())
        (self.root / 'next').write_text('second change\n')
        self.git('add', 'next')
        self.env['REVIEW_SEQUENCE'] = json.dumps([
            {'is_error': False, 'structured_output': {'decision': 'expand', 'reason': 'PRIVATE REVIEW OPINION'}},
            {'is_error': False, 'structured_output': {'decision': 'expand', 'reason': 'PRIVATE REVIEW OPINION'}},
            {'is_error': False, 'structured_output': {'decision': 'approve', 'reason': 'Checks support requirements'}},
        ])
        self.assert_allowed(self.invoke())
        self.assertEqual(self.calls(), 3)
        targeted = (self.root / 'prompt-2').read_text()
        expanded = (self.root / 'prompt-3').read_text()
        self.assertIn('Review scope: targeted', targeted)
        self.assertNotIn('+first', targeted)
        self.assertIn('Review scope: expanded', expanded)
        self.assertIn('+first', expanded)
        self.assertNotIn('PRIVATE REVIEW OPINION', expanded)
        self.assertIn('medium', (self.root / 'args-2').read_text())
        self.assertIn('high', (self.root / 'args-3').read_text())
        cached = json.loads((self.root / '.git/agent-review-claude-result').read_text())
        self.assertEqual([r['scope'] for r in cached['reviews']], ['targeted', 'expanded'])

    def test_expansion_is_bounded_and_unchanged_retry_stays_blocked(self):
        self.env['REVIEW_RESULT'] = json.dumps({'is_error': False, 'structured_output': {
            'decision': 'expand', 'reason': 'Unresolved cross-component invariant'}})
        self.assert_denied(self.invoke())
        self.assertEqual(self.calls(), 2)
        self.assert_denied(self.invoke())
        self.assertEqual(self.calls(), 2)

    def test_redesign_blocks_with_evidence_without_extra_reviews(self):
        self.env['REVIEW_RESULT'] = json.dumps({'is_error': False, 'structured_output': {
            'decision': 'redesign', 'reason': 'The proposed data model cannot enforce the required uniqueness'}})
        result = self.invoke()
        self.assert_denied(result)
        self.assertIn('required uniqueness', result.stdout)
        self.assertEqual(self.calls(), 1)

    def test_errors_and_missing_evidence_block(self):
        for output in ('not json', '{}', '{"is_error":true}', '{"is_error":false,"structured_output":{"decision":"invalid","reason":"finding"}}',
                       '{"is_error":false,"structured_output":{"decision":"approve","reason":""}}'):
            with self.subTest(output=output):
                self.env['REVIEW_RESULT'] = output
                self.assert_denied(self.invoke())
        self.verdict(True)
        self.env['REVIEW_EXIT'] = '1'
        self.assert_denied(self.invoke())
        del self.env['REVIEW_EXIT']
        self.transcript.unlink()
        self.assert_denied(self.invoke())

    def test_state_change_during_review_blocks(self):
        self.env['CHANGE_INDEX'] = '1'
        self.assert_denied(self.invoke())
        self.assertFalse((self.root / '.git/agent-review-claude-result').exists())

    def test_missing_rules_and_base_block(self):
        self.env['CLAUDE_REVIEW_BASE'] = 'missing-ref'
        self.assert_denied(self.invoke())
        del self.env['CLAUDE_REVIEW_BASE']
        (self.root / 'AGENTS.md').unlink()
        self.assert_denied(self.invoke())
        self.assertFalse((self.root / 'calls').exists())

    def test_another_remotes_main_branch_is_the_default_base(self):
        self.git('update-ref', '-d', 'refs/remotes/origin/main')
        self.git('remote', 'add', 'upstream', 'https://example.com/repo.git')
        self.git('update-ref', 'refs/remotes/upstream/main', 'HEAD')
        self.assert_allowed(self.invoke())
        prompt = (self.root / 'prompt').read_text()
        self.assertIn('+first', prompt)
        self.assertNotIn('+Review the diff.', prompt)

    def test_an_orphan_branch_is_reviewed_in_full(self):
        self.git('checkout', '-q', '--orphan', 'fresh')
        self.assert_allowed(self.invoke())
        prompt = (self.root / 'prompt').read_text()
        self.assertIn('+Review the diff.', prompt)
        self.assertIn('+first', prompt)

    def test_commands_that_can_change_the_reviewed_tree_block(self):
        for command in ('git commit -am "change"', 'git commit change', 'git add change && git commit',
                        'git -C /tmp commit', 'git commit -m "$(git add change)"',
                        'git commit -m x;./script', 'git commit -m x<(./script)', 'git commit -m foo#;./script',
                        'git commit -m *', 'git commit -m {message,change}'):
            with self.subTest(command=command):
                self.assert_denied(self.invoke(command))
        self.assertFalse((self.root / 'calls').exists())

    def test_non_commit_shell_commands_pass_without_review(self):
        for command in ('echo "$VAR"', 'echo "$(git status)"',
                        'for file in *.py; do echo "$file"; done',
                        'git log --grep commit', 'echo git commit', 'echo "git commit"'):
            with self.subTest(command=command):
                self.assert_allowed(self.invoke(command))
                self.assert_allowed(self.codex_event('PreToolUse', tool_input={'command': command}))
        self.assertFalse((self.root / 'calls').exists())

    def test_literal_worktree_target_reviews_its_index(self):
        target = self.root / 'other worktree'
        self.git('worktree', 'add', '-qb', 'other', str(target), 'HEAD')
        (target / 'target-change').write_text('target staged change')
        subprocess.run(['git', '-C', str(target), 'add', 'target-change'], check=True)
        self.assert_allowed(self.invoke(f'git -C "{target}" commit -m "change"'))
        self.assertFalse((self.root / 'calls').exists())
        self.assertIn('+target staged change', (target / 'prompt').read_text())
        self.assertNotIn('+first', (target / 'prompt').read_text())
        self.assertEqual(self.git('diff', '--cached', '--name-only'), 'change')
        (target / 'subdir').mkdir()
        link = self.root / 'link'
        link.symlink_to(target / 'subdir', target_is_directory=True)
        self.assert_allowed(self.invoke(f'git -C "{link}/.." commit -m "change"'))
        self.assertEqual((target / 'calls').read_text().count('review'), 1)

    def test_large_transcript_has_bounded_context_and_complete_evidence_hash(self):
        with self.transcript.open('a') as stream:
            for index in range(25000):
                stream.write(json.dumps({'type': 'assistant', 'message': {'content': [
                    {'type': 'tool_use', 'name': 'Bash', 'id': str(index), 'input': {'command': './kotlin build -m data -p jvm'}}]}}) + '\n')
                stream.write(json.dumps({'type': 'user', 'message': {'content': [
                    {'type': 'tool_result', 'tool_use_id': str(index), 'content': 'output ' * 640}]}}) + '\n')
        self.assertGreater(self.transcript.stat().st_size, 100_000_000)
        self.assert_allowed(self.invoke())
        prompt = (self.root / 'prompt').read_text()
        self.assertLess(len(prompt.encode()), 120000)
        self.assertIn('Review changes', prompt)
        self.assertIn('"omitted": true', prompt)
        self.assertIn(str(self.transcript), prompt)
        self.assert_allowed(self.invoke())
        self.assertEqual(self.calls(), 1)
        original = self.transcript.read_text()
        self.transcript.write_text(original.replace('output ', 'failed ', 1))
        self.assert_allowed(self.invoke())
        self.assertEqual(self.calls(), 2)

    def test_large_diff_has_readable_full_prompt(self):
        (self.root / 'change').write_text('large diff line\n' * 20000)
        self.git('add', 'change')
        self.assert_allowed(self.invoke())
        prompt = (self.root / 'prompt').read_text()
        self.assertLess(len(prompt.encode()), 120000)
        self.assertIn('Prompt truncated.', prompt)

    def codex_event(self, name, client='codex', **fields):
        hook = self.root / '.claude/hooks/review-claude-md.sh'
        hook.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(HOOK, hook)
        adapter = HOOK.parents[2] / 'scripts/agent-review-hook.py'
        event = {'hook_event_name': name, 'cwd': str(self.root), 'session_id': 'test-session',
                 'tool_input': {'command': 'git commit -m "change"'}, **fields}
        return subprocess.run(['python3', str(adapter), client], cwd=self.root, env=self.env, text=True,
                              capture_output=True, input=json.dumps(event))

    def test_codex_records_requirements_and_evidence_for_shared_review(self):
        self.assert_allowed(self.codex_event('UserPromptSubmit', prompt='Add the requested change'))
        self.assert_allowed(self.codex_event('PostToolUse', tool_input={'command': 'bash -n script.sh'},
                                           tool_use_id='syntax', tool_response='exit 0'))
        self.assert_allowed(self.codex_event('PreToolUse'))
        prompt = (self.root / 'prompt').read_text()
        self.assertEqual((self.root / 'client-1').read_text(), 'codex')
        args = json.loads((self.root / 'args-1').read_text())
        self.assertIn('read-only', args)
        self.assertIn('mcp_servers.mutating-service.enabled=false', args)
        self.assertIn('Add the requested change', prompt)
        self.assertIn('bash -n script.sh', prompt)
        self.assertIn('exit 0', prompt)
        self.assertEqual(self.calls(), 1)
        self.assert_allowed(self.codex_event('PreToolUse'))
        self.assertEqual(self.calls(), 1)

    def test_codex_does_not_review_ordinary_commands(self):
        self.assert_allowed(self.codex_event('PreToolUse', tool_input={'command': 'git status'}))
        self.assertFalse((self.root / 'calls').exists())

    def test_codex_requires_task_context_and_honors_denials(self):
        result = self.codex_event('PreToolUse')
        self.assertEqual(result.returncode, 2)
        self.assertTrue(result.stderr)
        self.assert_allowed(self.codex_event('PostToolUse', tool_input={'command': 'git status'},
                                           tool_use_id='status', tool_response='clean'))
        result = self.codex_event('PreToolUse')
        self.assertEqual(result.returncode, 2)
        self.assertTrue(result.stderr)
        self.assert_allowed(self.codex_event('UserPromptSubmit', prompt='Add the requested change'))
        self.verdict(False)
        self.assert_denied(self.codex_event('PreToolUse'))
        self.assert_denied(self.codex_event('PreToolUse'))
        self.assertEqual(self.calls(), 1)

    def test_codex_reviewer_failure_blocks(self):
        self.assert_allowed(self.codex_event('UserPromptSubmit', prompt='Add the requested change'))
        self.env['REVIEW_EXIT'] = '1'
        result = self.codex_event('PreToolUse')
        self.assertEqual(result.returncode, 2)
        self.assertTrue(result.stderr)

    def test_grok_events_and_inherited_claude_hook_share_review(self):
        self.assert_allowed(self.codex_event('UserPromptSubmit', client='grok', sessionId='grok-session',
                                           prompt='Add the requested Grok change'))
        self.assert_allowed(self.codex_event('PostToolUse', client='grok', sessionId='grok-session',
                                           toolInput={'command': 'bash -n script.sh'}, toolUseId='check',
                                           toolResult={'exit_code': 0, 'output': 'syntax valid'}))
        self.assert_allowed(self.codex_event('PreToolUse', client='grok', sessionId='grok-session',
                                           toolInput={'command': 'git commit -m "change"'}))
        self.assertEqual((self.root / 'client-1').read_text(), 'grok')
        self.assertIn('Add the requested Grok change', (self.root / 'prompt').read_text())
        self.assertIn('syntax valid', (self.root / 'prompt').read_text())
        self.assert_allowed(self.codex_event('PreToolUse', client='claude', sessionId='grok-session',
                                           toolInput={'command': 'git commit -m "change"'}))
        self.assertEqual(self.calls(), 1)

    def test_grok_truncated_command_blocks(self):
        result = self.codex_event('PreToolUse', client='grok', sessionId='grok-session',
                                  toolInputTruncated=True, toolInput={'command': 'git'})
        self.assertEqual(result.returncode, 2)
        self.assertIn('Truncated command', result.stderr)
        self.assertFalse((self.root / 'calls').exists())

    def test_review_approvals_are_separate_for_each_client(self):
        for client in ('claude', 'codex', 'grok'):
            self.assert_allowed(self.codex_event('UserPromptSubmit', client=client, prompt='Review changes'))
            self.assert_allowed(self.codex_event('PreToolUse', client=client,
                                               transcript_path=str(self.transcript)))
        self.assertEqual(self.calls(), 3)
        self.assertEqual([(self.root / f'client-{i}').read_text() for i in range(1, 4)],
                         ['claude', 'codex', 'grok'])

    def test_a_commit_into_another_directory_is_reviewed_by_its_repository(self):
        elsewhere = tempfile.TemporaryDirectory()
        self.addCleanup(elsewhere.cleanup)
        command = f'git -C {self.root} commit -m "change"'
        self.assert_allowed(self.codex_event('PreToolUse', client='claude', cwd=elsewhere.name,
                                             transcript_path=str(self.transcript), tool_input={'command': command}))
        self.assertIn('+first', (self.root / 'prompt').read_text())

    def test_a_subagents_commit_is_reviewed_with_its_own_checks(self):
        agent = self.transcript.with_suffix('') / 'subagents' / 'agent-abc.jsonl'
        agent.parent.mkdir(parents=True)
        agent.write_text(json.dumps({'type': 'assistant', 'message': {'content': [
            {'type': 'tool_use', 'name': 'Bash', 'id': 'check', 'input': {'command': './kotlin test -m domain -p jvm'}}]}}) + '\n'
            + json.dumps({'type': 'user', 'message': {'content': [
                {'type': 'tool_result', 'tool_use_id': 'check', 'content': '15 tests successful'}]}}) + '\n')
        self.assert_allowed(self.codex_event('PreToolUse', client='claude', transcript_path=str(self.transcript),
                                             agent_id='abc'))
        prompt = (self.root / 'prompt').read_text()
        self.assertIn('Review changes', prompt)
        self.assertIn('15 tests successful', prompt)
        self.assertIn(str(agent), prompt)

    def test_claude_adapter_uses_existing_transcript(self):
        self.assert_allowed(self.codex_event('PreToolUse', client='claude', transcript_path=str(self.transcript)))
        self.assertIn('Review changes', (self.root / 'prompt').read_text())


if __name__ == '__main__':
    unittest.main()
