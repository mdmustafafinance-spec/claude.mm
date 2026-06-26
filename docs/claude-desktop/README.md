# FinAgent — Claude Desktop MCP setup

This adds the **FinAgent** MCP server to Claude Desktop.

The reference config lives in [`claude_desktop_config.json`](./claude_desktop_config.json).

## Steps

1. Find your `uvx` path (GUI apps don't inherit your shell `PATH`, so use the
   absolute path):

   ```sh
   which uvx
   ```

   Common results: `~/.local/bin/uvx`, or `/opt/homebrew/bin/uvx` on macOS.
   If `uvx` isn't installed, install it with [uv](https://docs.astral.sh/uv/):
   `curl -LsSf https://astral.sh/uv/install.sh | sh`

2. Open (or create) your Claude Desktop config at the OS-specific path:

   - **macOS:** `~/Library/Application Support/Claude/claude_desktop_config.json`
   - **Windows:** `%APPDATA%\Claude\claude_desktop_config.json`
   - **Linux:** `~/.config/Claude/claude_desktop_config.json`

3. Add the `finagent` server, replacing `"command"` with the absolute path
   from step 1. If the file already has other `mcpServers`, merge this entry in
   rather than overwriting:

   ```json
   {
     "mcpServers": {
       "finagent": {
         "command": "/absolute/path/to/uvx",
         "args": ["--from", "finagent-mcp", "finagent"]
       }
     }
   }
   ```

4. Fully quit and restart Claude Desktop. FinAgent should appear in the
   MCP/tools list once it loads.
