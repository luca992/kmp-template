#!/usr/bin/env python3
# https://learn.chatgpt.com/docs/hooks
# https://github.com/xai-org/grok-build/blob/main/crates/codegen/xai-grok-hooks/src/event.rs
from collections import deque
import hashlib
import json
import os
from pathlib import Path
import re
import shlex
import signal
import subprocess
import sys
import tempfile
import time


def is_commit(command):
    stripped = re.sub(r"'[^']*'|\"[^\"]*\"", 'argument', command)
    pattern = (r'(^|[;&|(])\s*git(?:\s+(?:-c|-C)\s+\S+|\s+-\S+)*'
               r'\s+commit(?:\s|$)')
    return bool(re.search(pattern, stripped, re.IGNORECASE | re.MULTILINE))


def normalize_commit(event):
    command = event.get('tool_input', {}).get('command', '')
    if not is_commit(command):
        return {'commit': False}
    literal = r"""(?:'[^']*'|"[^"$`\\]*"|[\w./:@+-]+)"""
    option = rf"(?:--amend|--no-edit|--allow-empty|(?:-m|--message)[ \t]+{literal})"
    match = re.fullmatch(rf"git[ \t]+(?:-C[ \t]+(?P<directory>{literal})[ \t]+)?"
                         rf"commit(?P<options>(?:[ \t]+{option})*)[ \t]*", command)
    if not match:
        raise RuntimeError('Stage changes separately, then use standalone git commit with literal -C, '
                           '-m/--message, --amend, --no-edit or --allow-empty arguments.')
    directory = shlex.split(match['directory'])[0] if match['directory'] else '.'
    return {**event, 'commit': True, 'cwd': os.path.join(event['cwd'], directory),
            'tool_input': {'command': 'git commit' + match['options']}}


def lines(*paths):
    for path in paths:
        with open(path) as stream:
            yield from stream


def review_context(*paths):
    requests, evidence = deque(), deque()
    sizes = {'requests': 0, 'evidence': 0}
    omitted = False
    request_hash, evidence_hash = hashlib.sha256(), hashlib.sha256()
    commands = {}

    def remember(items, name, value, digest):
        nonlocal omitted
        encoded = json.dumps(value, ensure_ascii=False).encode()
        digest.update(encoded + b'\n')
        limit = 24000 if name == 'requests' else 32000
        if len(encoded) > limit:
            value = {'excerpt': encoded[:limit // 2].decode(errors='replace'), 'truncated': True}
            encoded = json.dumps(value, ensure_ascii=False).encode()
            omitted = True
        items.append(value)
        sizes[name] += len(encoded)
        while sizes[name] > limit:
            sizes[name] -= len(json.dumps(items.popleft(), ensure_ascii=False).encode())
            omitted = True

    for line in lines(*paths):
        record = json.loads(line)
        content = record.get('message', {}).get('content', [])
        if record.get('type') == 'user' and isinstance(content, str):
            remember(requests, 'requests', content, request_hash)
        elif isinstance(content, list):
            for block in content:
                if record.get('type') == 'assistant' and block.get('type') == 'tool_use' and block.get('name') == 'Bash':
                    command = block.get('input', {}).get('command', '')
                    if not is_commit(command):
                        commands[block['id']] = command
                elif record.get('type') == 'user' and block.get('type') == 'text':
                    remember(requests, 'requests', block['text'], request_hash)
                elif record.get('type') == 'user' and block.get('type') == 'tool_result':
                    command = commands.pop(block.get('tool_use_id'), None)
                    if command is not None:
                        remember(evidence, 'evidence', {'command': command, 'result': block.get('content')}, evidence_hash)
        while len(commands) > 1024:
            del commands[next(iter(commands))]
            omitted = True
    return {'requests': list(requests), 'evidence': list(evidence), 'omitted': omitted,
            'requests_hash': request_hash.hexdigest(), 'evidence_hash': evidence_hash.hexdigest(),
            'transcripts': [os.path.abspath(path) for path in paths]}


def review(client, effort):
    schema = json.dumps({'type': 'object', 'properties': {
        'decision': {'enum': ['approve', 'revise', 'expand', 'redesign']},
        'reason': {'type': 'string', 'minLength': 1}},
        'required': ['decision', 'reason'], 'additionalProperties': False})
    prompt = sys.stdin.read()
    started = time.monotonic()
    with tempfile.TemporaryDirectory(prefix='agent-review-') as directory:
        directory = Path(directory)
        full_prompt = directory / 'review.txt'
        full_prompt.write_text(prompt)
        encoded = prompt.encode()
        if len(encoded) > 120000:
            prompt = (encoded[:110000].decode(errors='replace') +
                      f'\nPrompt truncated. Read the complete review input at {full_prompt} before deciding.')
        schema_file = directory / 'schema.json'
        schema_file.write_text(schema)
        output_file = directory / 'result.json'
        if client == 'claude':
            command = ['claude', '-p', '--output-format', 'json', '--effort', effort,
                       '--json-schema', schema, '--tools', 'Read,Glob,Grep',
                       '--allowedTools', 'Read,Glob,Grep', '--permission-mode', 'dontAsk',
                       '--settings', '{"disableAllHooks":true}', '--strict-mcp-config',
                       '--mcp-config', '{"mcpServers":{}}', '--no-session-persistence']
        elif client == 'codex':
            codex = ['codex']
            for feature in ('hooks', 'apps', 'plugins', 'computer_use', 'browser_use',
                            'multi_agent', 'multi_agent_v2'):
                codex += ['--disable', feature]
            command = [*codex, '--no-daemon', '-a', 'never', 'exec', '--ephemeral',
                       '--sandbox', 'read-only', '-c', 'agents.enabled=false',
                       '-c', f'model_reasoning_effort="{effort}"',
                       '--output-schema', str(schema_file), '--output-last-message', str(output_file), '-']
            servers = json.loads(subprocess.check_output([*codex, 'mcp', 'list', '--json'], text=True))
            for server in servers:
                if not re.fullmatch(r'[A-Za-z0-9_-]+', server['name']):
                    raise RuntimeError('Unsupported MCP server name; cannot isolate reviewer.')
                command += ['-c', f'mcp_servers.{server["name"]}.enabled=false']
        elif client == 'grok':
            prompt_file = directory / 'prompt.txt'
            prompt_file.write_text(prompt)
            command = ['grok', '--prompt-file', str(prompt_file), '--output-format', 'json',
                       '--json-schema', schema, '--effort', effort, '--sandbox', 'read-only',
                       '--tools', 'Read,Glob,Grep', '--allow', 'Read,Glob,Grep',
                       '--disallowed-tools', 'search_tool,use_tool',
                       '--permission-mode', 'dontAsk', '--no-subagents', '--no-memory', '--no-auto-update']
        else:
            raise RuntimeError(f'Unsupported review client: {client}')
        environment = dict(os.environ)
        environment.pop('CLAUDECODE', None)
        result = subprocess.run(command, input=prompt, text=True, capture_output=True,
                                env=environment)
        if result.returncode:
            raise RuntimeError(f'{client} reviewer exited {result.returncode}: '
                               f'{result.stderr[-4000:] or result.stdout[-1000:]}')
        if client == 'codex':
            result = {'is_error': False, 'structured_output': json.loads(output_file.read_text())}
        else:
            result = json.loads(result.stdout)
            if client == 'grok':
                result = {'is_error': bool(result.get('error') or result.get('structuredOutputError')),
                          'structured_output': result.get('structuredOutput')}
        result['duration_ms'] = round((time.monotonic() - started) * 1000)
        print(json.dumps(result))


def main():
    event = json.load(sys.stdin)
    client = 'grok' if 'sessionId' in event else sys.argv[1]
    for source, target in [('sessionId', 'session_id'), ('toolInput', 'tool_input'),
                           ('toolUseId', 'tool_use_id'), ('toolResult', 'tool_response')]:
        if source in event:
            event[target] = event[source]
    name = event.get('hook_event_name', 'PreToolUse')
    if event.get('toolInputTruncated'):
        raise RuntimeError('Truncated command cannot be reviewed; commit blocked.')
    command = event.get('tool_input', {}).get('command', '')
    commit = is_commit(command)
    if name == 'PreToolUse' and not commit:
        return
    # A commit made with -C is reviewed by the repository it targets, which may not be the session's.
    target = normalize_commit(event)['cwd'] if commit else event['cwd']
    root = Path(subprocess.check_output(
        ['git', '-C', target, 'rev-parse', '--show-toplevel'], text=True).strip())
    git_dir = Path(subprocess.check_output(
        ['git', '-C', str(root), 'rev-parse', '--absolute-git-dir'], text=True).strip())
    session = hashlib.sha256(event['session_id'].encode()).hexdigest()
    transcript = git_dir / 'agent-review-context' / f'{client}-{session}.jsonl'
    records = []
    if name == 'UserPromptSubmit' and event.get('prompt'):
        records = [{'type': 'user', 'message': {'content': event['prompt']}}]
    elif name == 'PostToolUse' and not commit:
        call_id = event['tool_use_id']
        records = [
            {'type': 'assistant', 'message': {'content': [{'type': 'tool_use', 'name': 'Bash',
                'id': call_id, 'input': {'command': command}}]}},
            {'type': 'user', 'message': {'content': [{'type': 'tool_result', 'tool_use_id': call_id,
                'content': event['tool_response']}]}}
        ]
    if records:
        transcript.parent.mkdir(parents=True, exist_ok=True)
        descriptor = os.open(transcript, os.O_WRONLY | os.O_CREAT | os.O_APPEND, 0o600)
        try:
            os.write(descriptor, ''.join(json.dumps(record) + '\n' for record in records).encode())
        finally:
            os.close(descriptor)
    if name != 'PreToolUse':
        return
    if client == 'claude':
        transcript = Path(event['transcript_path'])
        # A subagent's tool calls carry its agent_id but the session's transcript; its own commands are in its own.
        agent_transcript = transcript.with_suffix('') / 'subagents' / f"agent-{event.get('agent_id')}.jsonl"
        if event.get('agent_id') and agent_transcript.exists():
            event['agent_transcript_path'] = str(agent_transcript)
    else:
        has_requirements = False
        if transcript.exists():
            with transcript.open() as stream:
                has_requirements = any(isinstance(json.loads(line)['message']['content'], str) for line in stream)
        if not has_requirements:
            raise RuntimeError('Submit the task requirements after trusting the review hooks, then retry.')
    event['transcript_path'] = str(transcript)
    event['review_client'] = client
    process = subprocess.Popen(
        ['bash', str(root / '.claude/hooks/review-claude-md.sh')],
        stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True, start_new_session=True)
    try:
        output, _ = process.communicate(json.dumps(event), timeout=1740)
    except subprocess.TimeoutExpired:
        os.killpg(process.pid, signal.SIGKILL)
        process.communicate()
        raise RuntimeError('Review timed out; commit blocked.')
    if process.returncode:
        raise RuntimeError('Review failed; commit blocked. See the preceding reviewer error.')
    if output.strip():
        result = json.loads(output)
        if result.get('hookSpecificOutput', {}).get('permissionDecision') != 'deny':
            raise RuntimeError('Invalid review response; commit blocked.')
        print(json.dumps(result))


if __name__ == '__main__':
    try:
        if sys.argv[1] == "--command":
            print(json.dumps(normalize_commit(json.load(sys.stdin))))
        elif sys.argv[1] == "--context":
            print(json.dumps(review_context(*sys.argv[2:]), ensure_ascii=False))
        elif sys.argv[1] == "--review":
            review(sys.argv[2], sys.argv[3])
        else:
            main()
    except Exception as error:
        if isinstance(error, subprocess.CalledProcessError) and error.stderr:
            print(error.stderr, file=sys.stderr)
        print(str(error), file=sys.stderr)
        print(json.dumps({'decision': 'block', 'reason': str(error)}))
        sys.exit(2)
