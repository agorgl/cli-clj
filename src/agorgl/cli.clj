(ns agorgl.cli
  (:require
   [clojure.string :as str]))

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
               (update sub-spec :options #(into (:options cur-spec) %))
               (update result :command conj arg))
        (assoc result :error [:unrecognized-command arg]))

      ;; arguments
      :else
      (if-let [arg-spec (nth (:arguments cur-spec) (count (:arguments result)) nil)]
        (if-not (:rest arg-spec)
          (recur args cur-spec (assoc-in result [:arguments (keyword (:name arg-spec))] arg))
          (assoc-in result [:arguments (keyword (:name arg-spec))] (into [arg] args)))
        (assoc result :error [:unexpected-argument arg])))))
