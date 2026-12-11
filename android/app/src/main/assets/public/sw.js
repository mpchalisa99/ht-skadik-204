/**
 * Copyright 2018 Google Inc. All Rights Reserved.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *     http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

// If the loader is already loaded, just stop.
if (!self.define) {
  let registry = {};

  // Used for `eval` and `importScripts` where we can't get script URL by other means.
  // In both cases, it's safe to use a global var because those functions are synchronous.
  let nextDefineUri;

  const singleRequire = (uri, parentUri) => {
    uri = new URL(uri + ".js", parentUri).href;
    return registry[uri] || (
      
        new Promise(resolve => {
          if ("document" in self) {
            const script = document.createElement("script");
            script.src = uri;
            script.onload = resolve;
            document.head.appendChild(script);
          } else {
            nextDefineUri = uri;
            importScripts(uri);
            resolve();
          }
        })
      
      .then(() => {
        let promise = registry[uri];
        if (!promise) {
          throw new Error(`Module ${uri} didn’t register its module`);
        }
        return promise;
      })
    );
  };

  self.define = (depsNames, factory) => {
    const uri = nextDefineUri || ("document" in self ? document.currentScript.src : "") || location.href;
    if (registry[uri]) {
      // Module is already loading or loaded.
      return;
    }
    let exports = {};
    const require = depUri => singleRequire(depUri, uri);
    const specialDeps = {
      module: { uri },
      exports,
      require
    };
    registry[uri] = Promise.all(depsNames.map(
      depName => specialDeps[depName] || require(depName)
    )).then(deps => {
      factory(...deps);
      return exports;
    });
  };
}
define(['./workbox-f0c192c2'], (function (workbox) { 'use strict';

  self.addEventListener('message', event => {
    if (event.data && event.data.type === 'SKIP_WAITING') {
      self.skipWaiting();
    }
  });

  /**
   * The precacheAndRoute() method efficiently caches and responds to
   * requests for URLs in the manifest.
   * See https://goo.gl/S9QRab
   */
  workbox.precacheAndRoute([{
    "url": "tactical-bg-sw.js",
    "revision": "4931fef0ea4feb9549cc9944d8d8c5e2"
  }, {
    "url": "registerSW.js",
    "revision": "1872c500de691dce40960bb85481de07"
  }, {
    "url": "index.html",
    "revision": "8bf3483431587634a4f388e05bf4918b"
  }, {
    "url": "icon.svg",
    "revision": "2c2e7d902fdf4111f70ba1ddd7dcee5d"
  }, {
    "url": "icon.png",
    "revision": "70da7a2df9e1770946878afc91c61c9d"
  }, {
    "url": "icon-512.png",
    "revision": "51b4a702a8139aafdfc540eb8e785eb1"
  }, {
    "url": "icon-192.png",
    "revision": "58e5bf89b2174dc89c5a53e9ff7c3e68"
  }, {
    "url": "favicon.ico",
    "revision": "b58266a5a09052e5f984f2331647b7fb"
  }, {
    "url": "apple-touch-icon.png",
    "revision": "580f1678cbdace907b58812893ab9ee5"
  }, {
    "url": "assets/index-BvLa255c.css",
    "revision": null
  }, {
    "url": "assets/index-BII2HHAX.js",
    "revision": null
  }, {
    "url": "icon.svg",
    "revision": "2c2e7d902fdf4111f70ba1ddd7dcee5d"
  }, {
    "url": "manifest.webmanifest",
    "revision": "7d5972a23596b44db061f8c7e136b141"
  }], {});
  workbox.cleanupOutdatedCaches();
  workbox.registerRoute(new workbox.NavigationRoute(workbox.createHandlerBoundToURL("index.html")));

}));
