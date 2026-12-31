// Runs in the background, also when the website is closed.

// News about a tracked flight from our backend (services/PushServices.java)
self.addEventListener("push", (event) => {
  const news = event.data?.json() ?? { title: "Flight news", body: "Open the website to read it.", url: "/status" };
  event.waitUntil(
    self.registration.showNotification(news.title, {
      body: news.body,
      tag: news.tag, // the same news replaces itself and never shows twice
      icon: "/icon.svg",
      data: { url: news.url },
    }),
  );
});

// A click opens the page about the news.
self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  const page = event.notification.data?.url ?? "/status";
  event.waitUntil(
    self.clients.matchAll({ type: "window", includeUncontrolled: true }).then((tabs) => {
      const tab = tabs.find((client) => new URL(client.url).pathname === page);
      return tab ? tab.focus() : self.clients.openWindow(page);
    }),
  );
});
