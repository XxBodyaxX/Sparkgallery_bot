# SPARK MUSIC v2

Responsive music workspace for Telegram Mini App / web.

## Features
- Unified in-app search results when provider API credentials are configured.
- Official embedded playback for YouTube, Spotify and SoundCloud.
- Local audio file playback, favorites, playlists, library and listening history.
- Direct public links can be added from the player.

## Frontend
The static frontend is hosted by GitHub Pages. Without a backend, local files and manually added links still work. Search requires the API service.

## Backend
Node.js 20+:

```bash
npm install
npm start
```

Set `window.SPARK_API_BASE` to `https://YOUR-SERVICE.onrender.com/api` before the main app script when the API runs on a separate domain.

## Free hosting
`render.yaml` defines a free Render web service. Connect this repo to Render and create the Blueprint. Free instances sleep after 15 minutes without traffic and may take about a minute to wake. Do not add billing details for the free plan.

## Provider access
- YouTube: create a Google Cloud project, enable YouTube Data API v3, create an API key and add it as `YOUTUBE_API_KEY` in Render. Default search quota is limited.
- Spotify: Personal developer tier requires the app owner to have Premium and allows up to five authorized users. Client Credentials supports public catalog search only; it does not enable full playback control. Official Spotify embeds are used for playback.
- SoundCloud: new API credentials currently require Artist Pro to register an app. Leave the API unconfigured unless you already have approved credentials. Public links can still use the official widget.

The app does not download provider audio. Provider restrictions and ads remain. Browser library/favorites/playlists/history are stored locally and are not synced. Local file object URLs may need reselecting after reload.

## Security
Never commit API secrets or put them in frontend code. Set credentials only in hosting environment variables.