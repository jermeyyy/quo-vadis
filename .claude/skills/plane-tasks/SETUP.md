# Plane MCP server setup

Lets Claude create and update work items. It runs through `.claude/scripts/plane-mcp`, needs
[`uv`](https://docs.astral.sh/uv/) and uses **your own** API key, so changes appear under your name. This repository is
public: never commit the key or the server address.

## On your computer

1. In Plane, create a token under Profile settings → Personal access tokens. It is shown only once. Plane also
   downloads it as a `secret-key-*.csv` file: delete that file afterwards.
2. Copy the token and save it outside the repo. On macOS, this takes it from the clipboard:

   ```bash
   mkdir -p ~/.config/quo-vadis && (umask 077; pbpaste > ~/.config/quo-vadis/plane-api-key)
   ```

3. Save the server address (scheme and host, no path) in `~/.config/quo-vadis/plane-base-url`.
4. Start a new Claude Code session in this folder and approve the `plane` server when asked.

The environment variables `PLANE_API_KEY` and `PLANE_BASE_URL` work too.

## In Claude Code on the web

Not tested yet. In the cloud environment's settings:

1. Allow the Plane host, and the hosts `uvx` downloads from (`pypi.org`, `files.pythonhosted.org`).
2. Set the environment variable `PLANE_BASE_URL`.
3. Save the token as a network secret for the Plane host with the header `X-API-Key`. Don't put it in an environment variable.

MCP servers load when a session starts, so only sessions started afterwards, from a branch that has `.mcp.json`, get the tools.
