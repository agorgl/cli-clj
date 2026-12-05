(ns agorgl.cli
  (:require
   [clojure.string :as str]))

(defn option-row
  "Returns a documentation row for an option specification."
  [{:keys [name alias argument description default]}]
  [(when alias
     (format "%s," alias))
   (if argument
     (format "%s <%s>" name argument)
     name)
   (if default
     (format "%s (default: %s)" description default)
     description)])

(defn command-row
  "Returns a documentation row for a subcommand specification."
  [{:keys [name description]}]
  [name description])

(defn align-table
  "Aligns a table of strings, optionally applying extra padding between columns."
  [rows & {:keys [padding] :or {padding 2}}]
  (let [column-widths (->> rows
                           (apply mapv vector)
                           (mapv (fn [col]
                                   (+ padding (apply max (map count col))))))
        fmt-str (apply str (map #(str "%-" % "s") column-widths))]
    (mapv #(str/trimr (apply format fmt-str (update-vals % str))) rows)))

(defn indent-lines
  "Indents lines by a specified number of spaces."
  [n lines]
  (let [padding (apply str (repeat n " "))]
    (mapv #(str padding %) lines)))

(defn- subcommand-spec [spec command]
  (loop [cur-spec spec
         [sub-cmd & sub-cmds] command]
    (if (nil? sub-cmd)
      cur-spec
      (let [sub-spec (first (filter #(= (:name %) sub-cmd) (:subcommands cur-spec)))]
        (recur (update sub-spec :options #(into (or % []) (:options cur-spec)))
               sub-cmds)))))

(defn usage [spec command]
  (let [sub-spec (subcommand-spec spec command)
        parts [(str/join " " (into [(:name spec)] command))
               (when (:subcommands sub-spec)
                 "[command]")
               (when (:options sub-spec)
                 "[options]")
               (when (:arguments sub-spec)
                 (->> (:arguments sub-spec)
                      (mapv #(format (if (:optional %) "[%s]" "<%s>") (:name %)))
                      (str/join " ")))]]
    (str/join " " (remove nil? parts))))

(defn help [spec command]
  (let [sub-spec (subcommand-spec spec command)
        prelude [(some sub-spec [:about :description])]
        usage ["Usage:"
               (str "  " (usage spec command))]
        commands (when (:subcommands sub-spec)
                   (into ["Commands:"]
                         (->> (:subcommands sub-spec)
                              (mapv command-row)
                              (align-table)
                              (indent-lines 2))))
        options (when (:options sub-spec)
                  (into ["Options:"]
                        (->> (:options sub-spec)
                             (mapv option-row)
                             (align-table)
                             (indent-lines 2))))]
    (->> [prelude usage commands options]
         (remove nil?)
         (interpose [""])
         (flatten)
         (vec))))

(defn- option?
  "Checks if passed argument is an option."
  [arg]
  (str/starts-with? arg "-"))

(defn- opt-key
  "Returns the option key for an option arg."
  [arg]
  (keyword (str/replace arg #"^--?" "")))

(defn- find-by
  "Finds the first map in `coll` where at least one key in `ks` has a value equal to `val`."
  [coll ks val]
  (some (fn [m]
          (when (some #(= (get m %) val) ks)
            m))
        coll))

(defn parse
  "Parses an argument vector according to a cli spec."
  [spec args]
  (loop [[arg & args] args
         cur-spec spec
         result {:command []
                 :options {}
                 :arguments {}}]
    (cond
      ;; end of input
      (nil? arg)
      (cond
        (seq (:subcommands cur-spec))
        (assoc result :error [:missing-command])

        (< (count (:arguments result)) (count (remove :optional (:arguments cur-spec))))
        (assoc result :error [:missing-argument (:name (nth (:arguments cur-spec) (count (:arguments result)) nil))])

        :else
        result)

      ;; options
      (option? arg)
      (if-let [opt-spec (find-by (:options cur-spec) [:name :alias] arg)]
        (if-not (:argument opt-spec)
          (recur args cur-spec (assoc-in result [:options (opt-key (:name opt-spec))] true))
          (let [[next-arg & args] args]
            (if (and (some? next-arg) (not (option? next-arg)))
              (recur args cur-spec (assoc-in result [:options (opt-key (:name opt-spec))] next-arg))
              (assoc result :error [:missing-option-argument arg]))))
        (assoc result :error [:unexpected-option arg]))

      ;; subcommands
      (seq (:subcommands cur-spec))
      (if-let [sub-spec (find-by (:subcommands cur-spec) [:name] arg)]
        (recur args
               (update sub-spec :options #(into (or % []) (:options cur-spec)))
               (update result :command conj arg))
        (assoc result :error [:unrecognized-command arg]))

      ;; arguments
      :else
      (if-let [arg-spec (nth (:arguments cur-spec) (count (:arguments result)) nil)]
        (if-not (:rest arg-spec)
          (recur args cur-spec (assoc-in result [:arguments (keyword (:name arg-spec))] arg))
          (assoc-in result [:arguments (keyword (:name arg-spec))] (into [arg] args)))
        (assoc result :error [:unexpected-argument arg])))))

(defn- error-str [[type param]]
  (case type
    :missing-command "missing command"
    :missing-argument (format "missing argument '%s'" param)
    :missing-option-argument (format "missing argument for option '%s'" param)
    :unexpected-option (format "unexpected option '%s'" param)
    :unrecognized-command (format "unrecognized command '%s'" param)
    :unexpected-argument (format "unexpected argument '%s'" param)))

(defn parse!
  "Convenience wrapper around `parse` that handles errors by printing them to stderr and exiting immediately."
  [spec args]
  (let [{:keys [command error] :as result} (parse spec args)]
    (when error
      (binding [*out* *err*]
        (println (format "error: %s" (error-str error)))
        (println (format "see '%s --help' for more information" (str/join " " (into [(:name spec)] command)))))
      (System/exit 1))
    result))
