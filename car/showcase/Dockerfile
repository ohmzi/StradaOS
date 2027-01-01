FROM nginx:alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY site /usr/share/nginx/html
COPY previews /usr/share/nginx/html/previews
# a changed file gets a new address, so a browser never mixes an old script or style with a new page
RUN cd /usr/share/nginx/html && for f in *.js *.css; do sed -i "s#\"$f\"#\"$f?v=$(md5sum "$f" | cut -c1-8)\"#" index.html; done
