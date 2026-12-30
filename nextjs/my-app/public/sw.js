// Needed for flight notifications. A click opens the flight status page.
self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  event.waitUntil(
    self.clients.matchAll({ type: "window", includeUncontrolled: true }).then((tabs) => {
      const tab = tabs.find((client) => client.url.includes("/status"));
      return tab ? tab.focus() : self.clients.openWindow("/status");
    }),
  );
});
